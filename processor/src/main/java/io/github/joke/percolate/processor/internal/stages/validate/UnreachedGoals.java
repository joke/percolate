package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.graph.Spot;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;

// Finds the goals that keep a method without a plan.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class UnreachedGoals {

    private final PlanWalk walk;

    // Each goal without a plan that root needs on some route, nearest first, with the first place that asks it.
    @VisibleForTesting
    Map<GoalNode, Spot> below(final GoalNode root, final Spot spot) {
        final var found = new LinkedHashMap<GoalNode, Spot>();
        levels(root, spot).forEach(found::putAll);
        return found;
    }

    // The same goals by their distance from root, so that a choice between equally near ones can ignore their order.
    @VisibleForTesting
    List<Map<GoalNode, Spot>> levels(final GoalNode root, final Spot spot) {
        final var levels = new ArrayList<Map<GoalNode, Spot>>();
        final var seen = new LinkedHashMap<GoalNode, Spot>(Map.of(root, spot));
        var level = Map.of(root, spot);
        while (!level.isEmpty()) {
            levels.add(level);
            level = next(level, seen.keySet());
            seen.putAll(level);
        }
        return levels;
    }

    // The goals without a plan that the goals of a level need and that are not seen.
    @VisibleForTesting
    Map<GoalNode, Spot> next(final Map<GoalNode, Spot> level, final Set<GoalNode> seen) {
        final var found = new LinkedHashMap<GoalNode, Spot>();
        level.forEach((goal, spot) -> collect(goal, requireNonNull(spot), seen, found));
        return found;
    }

    @VisibleForTesting
    void collect(final GoalNode goal, final Spot spot, final Set<GoalNode> seen, final Map<GoalNode, Spot> found) {
        goal.getRules()
                .forEach(rule -> walk.operands(goal, rule, spot, (needed, place) -> add(needed, place, seen, found)));
    }

    @VisibleForTesting
    void add(final GoalNode needed, final Spot place, final Set<GoalNode> seen, final Map<GoalNode, Spot> found) {
        if (!needed.isReached() && !seen.contains(needed)) {
            found.putIfAbsent(needed, place);
        }
    }
}
