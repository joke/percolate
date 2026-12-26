package io.github.joke.percolate.processor.internal.graph;

import jakarta.inject.Inject;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toUnmodifiableList;

// Finds the cheapest rule of each goal with the algorithm of Dijkstra for rules with more than one premise (Knuth,
// 1977). The result does not depend on an order and is correct for cycles, because an additional rule never makes a
// plan cheaper.
@NoArgsConstructor(onConstructor_ = @Inject)
public final class CostSettler {

    public void settle(final Collection<GoalNode> goals) {
        final var open = new PriorityQueue<Route>(comparing(Route::getCost));
        goals.stream().flatMap(goal -> goal.getRules().stream()).forEach(rule -> offer(rule, open));
        while (!open.isEmpty()) {
            settle(open.remove().getRule(), open);
        }
    }

    @VisibleForTesting
    void settle(final RuleNode rule, final Queue<Route> open) {
        if (rule.getGoal().isReached()) {
            return;
        }
        rule.getGoal().settle(rule);
        rule.getGoal().getUsers().forEach(user -> offer(user, open));
    }

    @VisibleForTesting
    void offer(final RuleNode rule, final Queue<Route> open) {
        if (!rule.getGoal().isReached() && rule.isReached()) {
            open.add(new Route(rule, rule.cost()));
        }
    }

    // Each rule that gives goal its lowest cost. A rule whose own cheapest plan needs goal is no alternative.
    public List<RuleNode> cheapest(final GoalNode goal) {
        return goal.getRules().stream()
                .filter(rule -> rule.isReached() && rule.cost().equals(goal.getCost()))
                .filter(rule -> !behind(rule).contains(goal))
                .collect(toUnmodifiableList());
    }

    // Each rule of goal that has a plan. A rule whose own cheapest plan needs goal is no alternative.
    public List<RuleNode> reached(final GoalNode goal) {
        return goal.getRules().stream()
                .filter(RuleNode::isReached)
                .filter(rule -> !behind(rule).contains(goal))
                .collect(toUnmodifiableList());
    }

    // Each goal of the cheapest plans of the premises of rule.
    @VisibleForTesting
    Set<GoalNode> behind(final RuleNode rule) {
        final var behind = new HashSet<GoalNode>();
        final var next = rule.needs().collect(toCollection(ArrayDeque::new));
        while (!next.isEmpty()) {
            follow(next.remove(), behind, next);
        }
        return behind;
    }

    @VisibleForTesting
    void follow(final GoalNode goal, final Set<GoalNode> behind, final Collection<GoalNode> next) {
        final var winner = goal.getWinner();
        if (behind.add(goal) && winner != null) {
            winner.needs().forEach(next::add);
        }
    }

    @Value
    static class Route {
        RuleNode rule;
        Cost cost;
    }
}
