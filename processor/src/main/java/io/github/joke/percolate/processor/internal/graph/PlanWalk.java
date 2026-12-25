package io.github.joke.percolate.processor.internal.graph;

import jakarta.inject.Inject;
import java.util.function.BiConsumer;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Spot.root;
import static java.util.Objects.requireNonNull;

// Walks the goals of a plan from the return value, and gives each goal the place that the walk came from.
@NoArgsConstructor(onConstructor_ = @Inject)
public class PlanWalk {

    // Each goal that a rule needs, with its place. The rest of a source path stands at the place of the path.
    public void operands(
            final GoalNode goal, final RuleNode rule, final Spot spot, final BiConsumer<GoalNode, Spot> consumer) {
        final var isRead = !goal.getGoal().getPath().isEmpty();
        rule.getOperands().forEach(operand -> operand.getGoal()
                .ifPresent(needed -> consumer.accept(needed, isRead ? spot : spot.of(operand))));
    }

    // Each goal of the cheapest plan of a method. Call it only if the method has a plan.
    public void chosen(final MethodPlan plan, final BiConsumer<GoalNode, Spot> consumer) {
        chosen(plan.getRoot(), root(plan.signature()), consumer);
    }

    @VisibleForTesting
    void chosen(final GoalNode goal, final Spot spot, final BiConsumer<GoalNode, Spot> consumer) {
        consumer.accept(goal, spot);
        operands(goal, requireNonNull(goal.getWinner()), spot, (needed, place) -> chosen(needed, place, consumer));
    }
}
