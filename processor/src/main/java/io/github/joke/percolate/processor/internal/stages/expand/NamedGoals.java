package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Binding.NONE;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;

// Creates the keys of the two goals into which a named method divides a mapping.
@RequiredArgsConstructor
class NamedGoals {

    private final GoalFactory goals;

    // The argument of the named method of goal: the same binding without the name.
    @VisibleForTesting
    GoalKey argument(final GoalKey goal, final TypeUse parameter) {
        return goals.to(goals.raised(goal, parameter), parameter).toBuilder()
                .binding(goals.known(goal.getBinding().withUsing(Optional.empty())))
                .build();
    }

    // The target from the result of the named method of goal, which has no declarations. It keeps the caller, because
    // a method that takes the complete source can return it again.
    @VisibleForTesting
    GoalKey result(final GoalKey goal, final TypeUse result) {
        return goals.raised(goal, result).toBuilder()
                .source(Optional.of(result))
                .path(List.of())
                .binding(NONE)
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .returnedBy(goal.using())
                .build();
    }
}
