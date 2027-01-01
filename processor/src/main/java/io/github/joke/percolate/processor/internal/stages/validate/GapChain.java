package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import jakarta.inject.Inject;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Premise.Kind.BRANCH;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Builds the chain from the result of a method to the gap: it follows the route of each goal as long as one route alone
// leads to a further place. Branches divide the chain, so that no branch hides what a different one misses.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class GapChain {

    private final PlanWalk walk;
    private final GapRoutes routes;

    // One chain, or one for each branch without a plan.
    @VisibleForTesting
    List<Chain> of(final GoalNode root, final Spot spot) {
        return follow(List.of(), new Link(root, spot, Optional.empty()), 0, new HashSet<>())
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Stream<Chain> follow(final List<Link> before, final Link link, final int start, final Set<GoalNode> seen) {
        final var goal = link.getGoal();
        seen.add(goal);
        final var selection = selection(goal);
        if (selection.isPresent()) {
            final var rule = selection.orElseThrow();
            final var chain = appended(before, link.through(rule));
            return needed(link, rule).stream()
                    .flatMap(branch -> follow(chain, branch, chain.size(), new HashSet<>(seen)));
        }
        final var leading = routes.leading(goal)
                .filter(rule -> !seen.contains(needed(link, rule).get(0).getGoal()));
        return leading.map(rule -> follow(
                        appended(before, link.through(rule)), needed(link, rule).get(0), start, seen))
                .orElseGet(() -> Stream.of(new Chain(appended(before, link), start)));
    }

    // The rule of the goal that selects one of several branches.
    @VisibleForTesting
    Optional<RuleNode> selection(final GoalNode goal) {
        return goal.getRules().stream()
                .filter(rule -> rule.getRule().getPremises().stream().anyMatch(premise -> premise.getKind() == BRANCH))
                .findFirst();
    }

    // The goals without a plan that the rule needs, each with its place.
    @VisibleForTesting
    List<Link> needed(final Link link, final RuleNode rule) {
        final var found = new LinkedHashMap<GoalNode, Spot>();
        walk.operands(link.getGoal(), rule, link.getSpot(), found::putIfAbsent);
        return found.entrySet().stream()
                .filter(entry -> !entry.getKey().isReached())
                .map(entry -> new Link(entry.getKey(), entry.getValue(), Optional.empty()))
                .collect(toUnmodifiableList());
    }

    // The value that a declared source path gives, at the end of its reads.
    @VisibleForTesting
    Link read(final Link link) {
        final var goal = link.getGoal();
        if (goal.getGoal().getPath().isEmpty()) {
            return link;
        }
        return routes.leading(goal).map(rule -> read(needed(link, rule).get(0))).orElse(link);
    }

    // The chains of each part that the rule at the end of a chain needs.
    @VisibleForTesting
    Stream<Chain> parts(final Chain chain, final RuleNode rule) {
        final var end = chain.end();
        final var before = appended(chain.getLinks().subList(0, chain.getLinks().size() - 1), end.through(rule));
        final var seen = before.stream().map(Link::getGoal).collect(toUnmodifiableList());
        return needed(end, rule).stream().flatMap(part -> follow(before, part, chain.getStart(), new HashSet<>(seen)));
    }

    @VisibleForTesting
    List<Link> appended(final List<Link> chain, final Link link) {
        return concat(chain.stream(), Stream.of(link)).collect(toUnmodifiableList());
    }

    // One goal of a chain with its place, and the rule that leads to the next one.
    @Value
    static class Link {
        GoalNode goal;
        Spot spot;
        Optional<RuleNode> via;

        @VisibleForTesting
        Link through(final RuleNode rule) {
            return new Link(goal, spot, Optional.of(rule));
        }
    }

    // The links from the result of the method to the gap. The reasons are searched from the link at start.
    @Value
    static class Chain {
        List<Link> links;
        int start;

        @VisibleForTesting
        Link top() {
            return links.get(start);
        }

        @VisibleForTesting
        Link end() {
            return links.get(links.size() - 1);
        }
    }
}
