package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.graph.Spot;
import jakarta.inject.Inject;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;

// Finds the goals that keep a method without a plan.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class UnreachedGoals {

    private final PlanWalk walk;

    // Each goal without a plan that root needs on some route, nearest first, with the first place that asks it.
    @VisibleForTesting
    Map<GoalNode, Spot> below(final GoalNode root, final Spot spot) {
        final var found = new LinkedHashMap<GoalNode, Spot>(Map.of(root, spot));
        final var pending = new ArrayDeque<GoalNode>(List.of(root));
        while (!pending.isEmpty()) {
            collect(pending.remove(), found, pending);
        }
        return found;
    }

    @VisibleForTesting
    void collect(final GoalNode goal, final Map<GoalNode, Spot> found, final Queue<GoalNode> pending) {
        final var spot = requireNonNull(found.get(goal));
        goal.getRules()
                .forEach(
                        rule -> walk.operands(goal, rule, spot, (needed, place) -> add(needed, place, found, pending)));
    }

    @VisibleForTesting
    void add(final GoalNode goal, final Spot spot, final Map<GoalNode, Spot> found, final Queue<GoalNode> pending) {
        if (!goal.isReached() && found.putIfAbsent(goal, spot) == null) {
            pending.add(goal);
        }
    }

    // Follows the first goal without a plan of the first rule, to the goal that no rule can reach. It gives the last
    // goal on this way whose type the author declared, because an error names no other type.
    @VisibleForTesting
    Miss closest(final GoalNode root, final Spot spot) {
        final var seen = new HashSet<GoalNode>();
        var miss = new Miss(root, spot);
        var declared = miss;
        while (seen.add(miss.getGoal())) {
            miss = next(miss).orElse(miss);
            declared = miss.getSpot().isDeclared() ? miss : declared;
        }
        return declared;
    }

    @VisibleForTesting
    Optional<Miss> next(final Miss current) {
        final var needed = new LinkedHashMap<GoalNode, Spot>();
        current.getGoal().getRules().stream()
                .findFirst()
                .ifPresent(rule -> walk.operands(current.getGoal(), rule, current.getSpot(), needed::putIfAbsent));
        return needed.entrySet().stream()
                .filter(entry -> !entry.getKey().isReached())
                .findFirst()
                .map(entry -> new Miss(entry.getKey(), entry.getValue()));
    }

    @Value
    static class Miss {
        GoalNode goal;
        Spot spot;
    }
}
