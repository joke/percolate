package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

// Creates the key of each goal: of the return value of a method, and of each premise of a rule. A key takes from its
// parent only what its own answer can depend on.
@RequiredArgsConstructor
class GoalFactory {

    private final ResolveCtx ctx;
    private final TypeDepth typeDepth;

    // The goal of the return value. The only mapped parameter is its source if no binding declares one.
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

    int signatureDepth(final TypeUse target, final MethodInputs inputs) {
        return inputs.getAll().stream()
                .map(Input::getType)
                .mapToInt(typeDepth::of)
                .reduce(typeDepth.of(target), Math::max);
    }

    // The goal of a target as the author declared it, without the facts of its place.
    GoalKey declared(final Binding binding, final TypeUse target, final MethodInputs inputs) {
        final var path = binding.directPath();
        final var source = path.stream().findFirst().flatMap(inputs::parameter).map(Input::getType);
        return GoalKey.builder()
                .source(source)
                .path(path.isEmpty() ? path : List.copyOf(path.subList(1, path.size())))
                .target(target)
                .binding(known(binding))
                .inputs(binding.isStructural() ? inputs : inputs.ambient())
                .element(false)
                .argument(false)
                .caller(Optional.empty())
                .ceiling(typeDepth.of(target))
                .build();
    }

    // A binding without options and members has no effect on the answer.
    Binding known(final Binding binding) {
        return binding.isStructural() || !binding.getOptions().isEmpty() ? binding : Binding.NONE;
    }

    // The same target from the source as a different type.
    GoalKey to(final GoalKey goal, final TypeUse type) {
        return goal.toBuilder().target(type).build();
    }

    // The rest of the path, from the value of one segment.
    GoalKey after(final GoalKey goal, final Read read) {
        final var path = goal.getPath();
        return raised(goal, read.getResult()).toBuilder()
                .source(Optional.of(read.getResult()))
                .path(path.subList(1, path.size()))
                .caller(Optional.empty())
                .build();
    }

    // The same goal with a type that a declaration names, which its premises can use.
    GoalKey raised(final GoalKey goal, final TypeUse declared) {
        return goal.toBuilder()
                .ceiling(Math.max(goal.getCeiling(), typeDepth.of(declared)))
                .build();
    }

    GoalKey member(final GoalKey goal, final String name, final Binding member, final TypeUse type) {
        return declared(member, type, goal.getInputs()).toBuilder()
                .element(goal.isElement())
                .argument(Goal.ARGUMENT.equals(name))
                .caller(goal.getCaller())
                .ceiling(Math.max(goal.getCeiling(), typeDepth.of(type)))
                .build();
    }

    GoalKey element(final GoalKey goal, final TypeUse item, final TypeUse type) {
        return goal.toBuilder()
                .source(Optional.of(item))
                .path(List.of())
                .target(type)
                .binding(Binding.NONE)
                .inputs(goal.getInputs().ambient())
                .element(true)
                .argument(false)
                .build();
    }

    // The same target for the content of a source that can be absent.
    GoalKey content(final GoalKey goal, final TypeUse content, final TypeUse type) {
        final var inputs = goal.getInputs();
        final var changed =
                inputs.implicit().map(input -> inputs.retyped(input, content)).orElse(inputs);
        return goal.toBuilder()
                .source(Optional.of(content))
                .path(List.of())
                .target(type)
                .inputs(changed)
                .build();
    }

    // Whether the source itself can be used as type.
    boolean passes(final GoalKey goal, final TypeUse type) {
        return goal.getSource().filter(value -> ctx.fits(value, type)).isPresent();
    }

    // Whether the premise takes the source as it is, so that it needs no goal.
    boolean isPassed(final GoalKey goal, final Premise premise) {
        return !goal.isStructural() && passes(goal, premise.getType());
    }

    // The goal that reaches premise, or empty if the source or an ambient input is the value.
    Optional<GoalKey> premiseGoal(final GoalKey goal, final Rule rule, final Premise premise) {
        // The parameter types of a method are declared types.
        final var parent = rule.getCall().isPresent() ? raised(goal, premise.getType()) : goal;
        switch (premise.getKind()) {
            case FROM:
                return isPassed(parent, premise) ? Optional.empty() : Optional.of(to(parent, premise.getType()));
            case EACH:
                return premise.getVariable().map(item -> element(parent, item, premise.getType()));
            case PRESENT:
                return premise.getVariable().map(content -> content(parent, content, premise.getType()));
            case MEMBER:
                return parent.getBinding()
                        .member(premise.getName())
                        .map(member -> member(parent, premise.getName(), member, premise.getType()));
            default:
                return Optional.empty();
        }
    }
}
