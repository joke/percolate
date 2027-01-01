package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalKey.Chain;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Binding.NONE;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.STEP;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.TEXT_STEP;
import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.TEXT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;
import static java.util.stream.Collectors.toUnmodifiableList;

// Creates the key of each goal: of the return value of a method, and of each premise of a rule. A key takes from its
// parent only what its own answer can depend on.
@RequiredArgsConstructor
class GoalFactory {

    private final ResolveCtx ctx;
    private final TypeDepth typeDepth;
    private final BodyGoals bodies;

    // The goal of the return value. The only mapped parameter is its source if no binding declares one.
    @VisibleForTesting
    GoalKey root(final ResolvedMethod method, final TypeUse target, final Binding binding, final MethodInputs inputs) {
        final var declared = declared(binding, target, inputs);
        final var implicit = binding.isBound() ? Optional.<Input>empty() : inputs.implicit();
        final var goal = implicit.map(input -> declared.toBuilder()
                        .source(Optional.of(input.getType()))
                        .build())
                .orElse(declared);
        return goal.toBuilder()
                .caller(Optional.of(method))
                .ceiling(signatureDepth(target, inputs))
                .build();
    }

    @VisibleForTesting
    int signatureDepth(final TypeUse target, final MethodInputs inputs) {
        return inputs.getAll().stream()
                .map(Input::getType)
                .mapToInt(typeDepth::declared)
                .reduce(typeDepth.declared(target), Math::max);
    }

    // The goal of a target as the author declared it, without the facts of its place.
    @VisibleForTesting
    GoalKey declared(final Binding binding, final TypeUse target, final MethodInputs inputs) {
        final var path = binding.directPath();
        final var source = path.stream().findFirst().flatMap(inputs::published).map(Input::getType);
        return GoalKey.builder()
                .source(source)
                .path(path.isEmpty() ? path : List.copyOf(path.subList(1, path.size())))
                .target(target)
                .binding(known(binding))
                .inputs(visible(binding, inputs))
                .chain(NO_STEP)
                .caller(Optional.empty())
                .ceiling(typeDepth.declared(target))
                .build();
    }

    // A target with members and a method that gets the parameters by name can use each input by its name.
    @VisibleForTesting
    MethodInputs visible(final Binding binding, final MethodInputs inputs) {
        return binding.isStructural() || binding.isByName() ? inputs : inputs.ambient();
    }

    // A binding without options, members, branches and a named method has no effect on the answer.
    @VisibleForTesting
    Binding known(final Binding binding) {
        return binding.isStructural() || isDeclaration(binding) ? binding : NONE;
    }

    @VisibleForTesting
    boolean isDeclaration(final Binding binding) {
        return !binding.getOptions().isEmpty()
                || binding.getUsing().isPresent()
                || !binding.getBranches().isEmpty();
    }

    // The same target from the source as a different type.
    @VisibleForTesting
    GoalKey to(final GoalKey goal, final TypeUse type) {
        return goal.toBuilder().target(type).chain(NO_STEP).build();
    }

    // The rest of the path, from the value of one segment.
    @VisibleForTesting
    GoalKey after(final GoalKey goal, final Read read) {
        final var path = goal.getPath();
        return raised(goal, read.getResult()).toBuilder()
                .source(Optional.of(read.getResult()))
                .path(path.subList(1, path.size()))
                .caller(Optional.empty())
                .chain(NO_STEP)
                .build();
    }

    // The goal of a step that reads only from a present value: from, which can be absent, becomes to. It has no
    // declarations and only the ambient inputs, and only its rule is used, never its premises.
    @VisibleForTesting
    GoalKey absent(final GoalKey goal, final TypeUse from, final TypeUse to) {
        return raised(goal, to).toBuilder()
                .source(Optional.of(from))
                .path(List.of())
                .target(to)
                .binding(NONE)
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .caller(Optional.empty())
                .defaulted(false)
                .returnedBy(Optional.empty())
                .build();
    }

    // The same goal with a type that a declaration names, which its premises can use.
    @VisibleForTesting
    GoalKey raised(final GoalKey goal, final TypeUse declared) {
        return goal.toBuilder()
                .ceiling(Math.max(goal.getCeiling(), typeDepth.declared(declared)))
                .build();
    }

    @VisibleForTesting
    GoalKey member(final GoalKey goal, final Binding member, final TypeUse type) {
        return declared(member, type, goal.getInputs()).toBuilder()
                .caller(goal.getCaller())
                .ceiling(Math.max(goal.getCeiling(), typeDepth.declared(type)))
                .build();
    }

    // The value of the argument of a default is replaced by it when it is absent.
    @VisibleForTesting
    GoalKey fed(final GoalKey member, final String name) {
        return ARGUMENT.equals(name) ? member.toBuilder().defaulted(true).build() : member;
    }

    // Whether the source itself can be used as type.
    @VisibleForTesting
    boolean passes(final GoalKey goal, final TypeUse type) {
        return goal.source().filter(value -> ctx.fits(value, type)).isPresent();
    }

    // Whether Java accepts the source as type.
    @VisibleForTesting
    boolean accepts(final GoalKey goal, final TypeUse type) {
        return goal.source().filter(value -> ctx.isAssignable(value, type)).isPresent();
    }

    // Whether the premise takes the source as it is, so that it needs no goal. An argument of a call also takes what
    // Java converts there.
    @VisibleForTesting
    boolean isPassed(final GoalKey goal, final Rule rule, final Premise premise) {
        if (goal.isStructural()) {
            return false;
        }
        return rule.getKind() == CALL ? accepts(goal, premise.getType()) : passes(goal, premise.getType());
    }

    // The goal that reaches premise, or empty if the source or an ambient input is the value.
    @VisibleForTesting
    Optional<GoalKey> premiseGoal(final GoalKey goal, final Rule rule, final Premise premise) {
        final var parent = parent(goal, rule, premise);
        if (premise.getKind() == TEXT) {
            return Optional.of(text(parent, rule, premise));
        }
        return premise.isScoped() ? bodies.goal(this, parent, premise) : unscopedGoal(parent, rule, premise);
    }

    // The parameter types of a method are declared types.
    @VisibleForTesting
    GoalKey parent(final GoalKey goal, final Rule rule, final Premise premise) {
        return rule.getCall().isPresent() ? raised(goal, premise.getType()) : goal;
    }

    // The text that the author wrote is the source, with the options of the target that the rule did not use.
    @VisibleForTesting
    GoalKey text(final GoalKey goal, final Rule rule, final Premise premise) {
        final var options = goal.options().stream()
                .filter(option -> !rule.getConsumed().contains(option))
                .collect(toUnmodifiableList());
        return goal.toBuilder()
                .source(premise.getVariable())
                .path(List.of())
                .target(premise.getType())
                .binding(known(new Binding(options, Map.of(), List.of(), false, Set.of())))
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .build();
    }

    @VisibleForTesting
    Optional<GoalKey> unscopedGoal(final GoalKey goal, final Rule rule, final Premise premise) {
        switch (premise.getKind()) {
            case INPUT:
                return argumentByName(goal, premise);
            case MEMBER:
                return memberGoal(goal, premise);
            case FROM:
                return stepGoal(goal, rule, premise);
            default:
                return Optional.empty();
        }
    }

    @VisibleForTesting
    Optional<GoalKey> memberGoal(final GoalKey goal, final Premise premise) {
        return goal.getBinding()
                .member(premise.getName())
                .map(member -> member(goal, member, premise.getType()))
                .map(key -> fed(key, premise.getName()));
    }

    @VisibleForTesting
    Optional<GoalKey> stepGoal(final GoalKey goal, final Rule rule, final Premise premise) {
        return isPassed(goal, rule, premise) ? Optional.empty() : Optional.of(step(goal, rule, premise.getType()));
    }

    // The argument that the parameter of the mapper method with the name of premise becomes, or empty if Java accepts
    // the parameter as it is. It has no declarations, and it keeps the caller, so a call can still never end.
    @VisibleForTesting
    Optional<GoalKey> argumentByName(final GoalKey goal, final Premise premise) {
        return goal.getInputs()
                .published(premise.getName())
                .map(Input::getType)
                .filter(source -> !ctx.isAssignable(source, premise.getType()))
                .map(source -> to(raised(raised(goal, source), premise.getType()), premise.getType()).toBuilder()
                        .source(Optional.of(source))
                        .path(List.of())
                        .binding(NONE)
                        .inputs(goal.getInputs().ambient())
                        .build());
    }

    // The value that a call or a conversion needs is a step of a chain. The value of each other rule is not.
    @VisibleForTesting
    GoalKey step(final GoalKey goal, final Rule rule, final TypeUse type) {
        return isStep(rule)
                ? to(goal, type).toBuilder().chain(chainOf(goal, rule, type)).build()
                : to(goal, type);
    }

    @VisibleForTesting
    boolean isStep(final Rule rule) {
        return rule.getKind() == CALL || rule.getKind() == CONVERT;
    }

    // A text that a method reads, made from a value that is no text, is a step of its own.
    @VisibleForTesting
    Chain chainOf(final GoalKey goal, final Rule rule, final TypeUse type) {
        return isReadText(goal, rule, type) ? TEXT_STEP : STEP;
    }

    @VisibleForTesting
    boolean isReadText(final GoalKey goal, final Rule rule, final TypeUse type) {
        return rule.getKind() == CALL
                && isString(type)
                && goal.source().filter(this::isNoString).isPresent();
    }

    @VisibleForTesting
    boolean isString(final TypeUse type) {
        return ctx.isType(type, "java.lang.String");
    }

    @VisibleForTesting
    boolean isNoString(final TypeUse type) {
        return !isString(type);
    }
}
