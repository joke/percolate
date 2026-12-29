package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.Input;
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
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static javax.lang.model.element.Modifier.ABSTRACT;

// Which calls a goal cannot use: an ambient value is missing, or the call only repeats the generated method.
@RequiredArgsConstructor
class CallRules {

    private final ResolveCtx ctx;
    private final ParameterNames names;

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
        final Supplier<String> text = () -> goal.getReturnedBy()
                .map(name -> resultMessage(name, type, caller))
                .orElseGet(() -> message(call, type, caller));
        final Supplier<String> advice =
                () -> goal.getReturnedBy().map(name -> resultCorrection(type)).orElseGet(() -> correction(call, type));
        return Refusal.at(place -> Optional.of(type)
                        .filter(source -> readsSource(goal, source))
                        .map(source -> text.get()))
                .correcting(place -> advice.get())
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
        final var missing = "no conversion from " + source.getType() + " to " + caller.getReturnType();
        return isUsed(call)
                ? missing + ": '" + call.getMethod().getMethod().getSimpleName()
                        + "(…)' of a used type has the same types, and percolate does not delegate an abstract method"
                        + " to it"
                : missing;
    }

    @VisibleForTesting
    String correction(final MethodCandidate call, final TypeUse source) {
        final var advice = " a method that converts " + source.getType() + ", or a part of it such as its element type";
        return isUsed(call) ? "Remove one of the two methods, or add" + advice : "Add" + advice;
    }

    // The source is what a named method returns. That method took the complete source, so it can return it again. The
    // text names the generated method, so that each method that it could call gives the same text.
    @VisibleForTesting
    String resultMessage(final String name, final TypeUse source, final ResolvedMethod caller) {
        return "no conversion from " + source.getType() + " to " + caller.getReturnType()
                + ": percolate does not call '"
                + caller.getMethod().getSimpleName() + "(…)' again on the result of using = \"" + name + "\", because '"
                + name + "' takes the complete source and can return it, so that the calls would never end";
    }

    @VisibleForTesting
    String resultCorrection(final TypeUse source) {
        return "Name a part of the source, or add a method with a body that converts " + source.getType();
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
        final var unnamed = unnamedKey(rule, premise, input);
        if (unnamed.isPresent()) {
            final var advice = ", or write the key in @Ambient(\"…\")";
            return Optional.of(Refusal.of(subjectOf(rule), unnamed.orElseThrow() + advice + suffix(rule)));
        }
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

    // Why the parameter of the mapper method that premise asks for cannot be used, or empty if it can. Unknown names
    // never connect two methods.
    @VisibleForTesting
    Optional<Refusal> missingArgument(final GoalKey goal, final Rule rule, final Premise premise) {
        final var unnamed = rule.getCall()
                .flatMap(call -> names.unknown(call.getMethod().getMethod()))
                .or(goal.getInputs()::unnamed);
        if (unnamed.isPresent()) {
            return Optional.of(Refusal.of(subjectOf(rule), unnamed.orElseThrow() + suffix(rule)));
        }
        if (goal.getInputs().published(premise.getName()).isPresent()) {
            return Optional.empty();
        }
        final var text = "no parameter of the mapper method has the name '" + premise.getName() + "'";
        return Optional.of(Refusal.of(subjectOf(rule), text + suffix(rule)));
    }

    // What an error says if the key is the name of a parameter that a class file does not contain, on the side of the
    // called method or of the one that supplies the value. Such names never connect two methods.
    @VisibleForTesting
    Optional<String> unnamedKey(final Rule rule, final Premise premise, final Optional<Input> input) {
        return rule.getCall()
                .filter(call -> premise.getKey().equals(premise.getName()))
                .flatMap(call -> names.unknown(call.getMethod().getMethod()))
                .or(() -> input.filter(not(Input::isKeyKnown)).flatMap(Input::getUnnamed));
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
