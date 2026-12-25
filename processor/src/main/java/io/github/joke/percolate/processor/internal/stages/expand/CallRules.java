package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.ThisReceiver;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.IntStream.range;
import static javax.lang.model.element.Modifier.ABSTRACT;

// Which calls a goal cannot use: an ambient value is missing, or the call only repeats the generated method.
@RequiredArgsConstructor
class CallRules {

    private final ResolveCtx ctx;

    // A call of a method with the types of the generated one, before a part of the source is read. An abstract method
    // would call itself without an end. A method of a used type is refused too, because the author declared the
    // abstract
    // method so that percolate generates its body.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        return rule.getCall().filter(call -> isUsed(call) || isAbstract(call)).flatMap(call -> goal.getCaller()
                .filter(caller -> hasSameTypes(call.getMethod(), caller))
                .flatMap(caller -> argument(rule)
                        .filter(type -> !(goal.isElement() && passes(goal, type)))
                        .map(type -> endless(goal, call, type, caller))));
    }

    @VisibleForTesting
    Refusal endless(final GoalKey goal, final MethodCandidate call, final TypeUse type, final ResolvedMethod caller) {
        return Refusal.at(place -> Optional.of(message(call, type, caller)).filter(text -> readsSource(goal, type)))
                .asFallback(true);
    }

    @VisibleForTesting
    boolean passes(final GoalKey goal, final TypeUse type) {
        return goal.source().filter(source -> ctx.fits(source, type)).isPresent();
    }

    // Else the source of the target is another value, and the text would name a type that the author did not declare.
    @VisibleForTesting
    boolean readsSource(final GoalKey goal, final TypeUse type) {
        return goal.source()
                .filter(source -> ctx.isAssignable(source.getType(), type.getType()))
                .isPresent();
    }

    // The type of the parameter that is no ambient value.
    @VisibleForTesting
    Optional<TypeUse> argument(final Rule rule) {
        return rule.getPremises().stream()
                .filter(premise -> premise.getKind() != Premise.Kind.NAMED)
                .map(Premise::getType)
                .findFirst();
    }

    @VisibleForTesting
    String message(final MethodCandidate call, final TypeUse source, final ResolvedMethod caller) {
        final var reason = isUsed(call)
                ? "(…)' of a used type has the same types, and percolate does not delegate an abstract method to it."
                        + " Remove one of the two methods, or add"
                : "(…)' would call the generated method again on its whole source and never end. Add";
        return "no conversion from " + source.getType() + " to " + caller.getReturnType() + ": '"
                + call.getMethod().getMethod().getSimpleName() + reason + " a method that converts "
                + source.getType() + ", or a part of it such as its element type";
    }

    @VisibleForTesting
    boolean isUsed(final MethodCandidate call) {
        return !(call.getReceiver() instanceof ThisReceiver);
    }

    @VisibleForTesting
    boolean isAbstract(final MethodCandidate call) {
        return call.getMethod().getMethod().getModifiers().contains(ABSTRACT);
    }

    @VisibleForTesting
    boolean hasSameTypes(final ResolvedMethod a, final ResolvedMethod b) {
        final var paramsA = a.getParameterTypes();
        final var paramsB = b.getParameterTypes();
        return paramsA.size() == paramsB.size()
                && ctx.isSameType(a.getReturnType(), b.getReturnType())
                && range(0, paramsA.size()).allMatch(i -> ctx.isSameType(paramsA.get(i), paramsB.get(i)));
    }

    // Why the ambient value of premise cannot be used, or empty if it can.
    @VisibleForTesting
    Optional<Refusal> missingInput(final GoalKey goal, final Rule rule, final Premise premise) {
        final var input = goal.getInputs().named(premise.getKey());
        if (input.filter(found -> ctx.isAssignable(found.getType(), premise.getType()))
                .isPresent()) {
            return Optional.empty();
        }
        final var reason = input.map(found -> mismatch(found.getType(), premise.getType()))
                .orElse(", which no enclosing scope publishes");
        final var text =
                "port '" + premise.getName() + "' names scope input '" + premise.getKey() + "'" + reason + suffix(rule);
        return Optional.of(Refusal.of(subjectOf(rule), text));
    }

    @VisibleForTesting
    String mismatch(final TypeUse found, final TypeUse demanded) {
        return " of type " + found.text() + ", not assignable to declared type " + demanded.text()
                + absence(found, demanded);
    }

    @VisibleForTesting
    String absence(final TypeUse declared, final TypeUse demanded) {
        return declared.getNullness().fits(demanded.getNullness()) ? "" : ", because the value can be null";
    }

    // The called method if the mapper declares it. A used type can come from a library without source.
    @VisibleForTesting
    Subject subjectOf(final Rule rule) {
        return rule.getCall()
                .filter(call -> !isUsed(call))
                .map(call -> Subjects.of(call.getMethod().getMethod(), null, null))
                .orElseGet(Subjects::none);
    }

    @VisibleForTesting
    String suffix(final Rule rule) {
        return rule.getCall().filter(this::isUsed).isPresent() ? " (required by " + rule.getLabel() + ")" : "";
    }
}
