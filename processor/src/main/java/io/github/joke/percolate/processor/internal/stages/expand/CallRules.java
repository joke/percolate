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
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static javax.lang.model.element.Modifier.ABSTRACT;

// Which calls a goal cannot use: an ambient value is missing, or the call only repeats the generated method.
@RequiredArgsConstructor
class CallRules {

    private final ResolveCtx ctx;

    // A method is no candidate for its own complete source. An abstract method with the types of the generated one
    // would call it back without an end. A method of a used type with these types is refused too, because the author
    // declared the abstract method so that percolate generates its body. A nullable method and its non-null twin have
    // different types, so one can call the other.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        return rule.getCall().flatMap(call -> goal.getCaller()
                .filter(caller -> repeats(call, caller))
                .flatMap(caller -> argument(rule).map(type -> endless(goal, call, type, caller))));
    }

    @VisibleForTesting
    boolean repeats(final MethodCandidate call, final ResolvedMethod caller) {
        return call.getMethod().equals(caller) || (isDelegated(call) && hasSameTypes(call.getMethod(), caller));
    }

    // Percolate writes the body of an abstract method, and a method of a used type stands for one.
    @VisibleForTesting
    boolean isDelegated(final MethodCandidate call) {
        return isUsed(call) || isAbstract(call);
    }

    @VisibleForTesting
    Refusal endless(final GoalKey goal, final MethodCandidate call, final TypeUse type, final ResolvedMethod caller) {
        return Refusal.at(place -> Optional.of(message(call, type, caller)).filter(text -> readsSource(goal, type)))
                .asFallback(true);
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

    // Whether percolate writes the body of the method.
    @VisibleForTesting
    boolean isGenerated(final MethodCandidate call) {
        return !isUsed(call) && isAbstract(call);
    }

    // The nullness of each type is compared too.
    @VisibleForTesting
    boolean hasSameTypes(final ResolvedMethod a, final ResolvedMethod b) {
        return signature(a).equals(signature(b));
    }

    @VisibleForTesting
    List<TypeUse> signature(final ResolvedMethod method) {
        final var parameters = method.getMethod().getParameters();
        return concat(
                        Stream.of(ctx.typeUse(method.getReturnType(), method.getMethod())),
                        range(0, parameters.size())
                                .mapToObj(index ->
                                        ctx.typeUse(method.getParameterTypes().get(index), parameters.get(index))))
                .collect(toUnmodifiableList());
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
                .orElse(", which no enclosing method supplies");
        final var text = "the parameter '" + premise.getName() + "' of the method needs the ambient value '"
                + premise.getKey() + "'" + reason + suffix(rule);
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
