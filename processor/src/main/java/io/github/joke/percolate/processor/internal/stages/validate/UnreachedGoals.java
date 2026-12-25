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
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

// Finds the goals that keep a method without a plan.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class UnreachedGoals {

    private final PlanWalk walk;

    // Each goal without a plan that root needs on some route, nearest first, with the first place that asks it.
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
        final var spot = Objects.requireNonNull(found.get(goal));
        goal.getRules()
                .forEach(rule -> walk.operands(goal, rule, spot, (needed, place) -> {
                    if (!needed.isReached() && found.putIfAbsent(needed, place) == null) {
                        pending.add(needed);
                    }
                }));
    }

    // Follows the first goal without a plan of the first rule, to the goal that no rule can reach.
    Miss closest(final GoalNode root, final Spot spot) {
        final var seen = new HashSet<GoalNode>();
        var miss = new Miss(root, spot);
        while (seen.add(miss.getGoal())) {
            miss = next(miss).orElse(miss);
        }
        return miss;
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
