package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Binding.NONE;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.BRANCH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.OTHERWISE;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;

// The key of the goal behind a premise with a body of its own: the content of a lambda or of a branch.
@RequiredArgsConstructor
class BodyGoals {

    private final TypeShapes shapes;

    @VisibleForTesting
    GoalKey element(final GoalKey goal, final TypeUse item, final TypeUse type) {
        return goal.toBuilder()
                .source(Optional.of(item))
                .path(List.of())
                .target(type)
                .binding(NONE)
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .caller(Optional.empty())
                .defaulted(false)
                .returnedBy(Optional.empty())
                .build();
    }

    // The same target for the content of a source that can be absent.
    @VisibleForTesting
    GoalKey content(final GoalKey goal, final TypeUse content, final TypeUse type) {
        final var inputs = goal.getInputs();
        final var changed =
                inputs.implicit().map(input -> inputs.retyped(input, content)).orElse(inputs);
        return goal.toBuilder()
                .source(Optional.of(content))
                .path(List.of())
                .target(contentTarget(goal, type))
                .inputs(changed)
                .chain(NO_STEP)
                .build();
    }

    // The result of a named method can be null for a present value too, so the content is nullable if the target takes
    // that. Without a name, the content of equal types is mapped as equal types.
    @VisibleForTesting
    TypeUse contentTarget(final GoalKey goal, final TypeUse type) {
        return goal.using().isPresent() && shapes.takesNull(goal.target(), type) ? type.withNullness(NULLABLE) : type;
    }

    // The goal of a body of its own. Only the body for a value without a branch has no variable.
    @VisibleForTesting
    Optional<GoalKey> goal(final GoalFactory factory, final GoalKey goal, final Premise premise) {
        if (premise.getKind() == OTHERWISE) {
            return Optional.of(otherwise(factory, goal));
        }
        return premise.getVariable().map(variable -> variableGoal(factory, goal, premise, variable));
    }

    @VisibleForTesting
    GoalKey variableGoal(final GoalFactory factory, final GoalKey goal, final Premise premise, final TypeUse variable) {
        if (premise.getKind() == BRANCH) {
            return branch(factory, goal, variable, premise.getType());
        }
        return premise.getKind() == EACH
                ? element(goal, variable, premise.getType())
                : content(goal, variable, premise.getType());
    }

    // The value of a branch is the complete source as its subtype, so it keeps the caller. It has no declarations.
    @VisibleForTesting
    GoalKey branch(final GoalFactory factory, final GoalKey goal, final TypeUse subtype, final TypeUse target) {
        final var declared = target.withNullness(goal.target().getNullness());
        return factory.raised(factory.raised(goal, subtype), declared).toBuilder()
                .source(Optional.of(subtype))
                .path(List.of())
                .target(declared)
                .binding(NONE)
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .defaulted(false)
                .returnedBy(Optional.empty())
                .build();
    }

    // The same goal without its branches.
    @VisibleForTesting
    GoalKey otherwise(final GoalFactory factory, final GoalKey goal) {
        return goal.toBuilder()
                .binding(factory.known(goal.getBinding().withBranches(List.of())))
                .chain(NO_STEP)
                .build();
    }
}
