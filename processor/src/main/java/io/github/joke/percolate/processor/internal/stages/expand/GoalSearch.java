package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.Operand;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.source;
import static java.util.Comparator.comparingInt;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// Finds each goal that a root needs, and all rules for it. It never chooses: the cost decides later. One table and one
// work list serve the complete mapper (design D3 of change conversion-goals), so equal goals are asked one time.
@RequiredArgsConstructor
class GoalSearch {

    private final List<ExpansionStrategy> strategies;
    private final ResolveCtx ctx;
    private final GoalFactory goals;
    private final Structure structure;
    private final RuleAdmission admission;
    private final SearchLimits limits;

    private final ConcurrentMap<GoalKey, GoalNode> table = new ConcurrentHashMap<>();
    private final Deque<GoalNode> open = new ArrayDeque<>();

    // The node of root, with each goal below it expanded.
    @VisibleForTesting
    GoalNode search(final GoalKey root) {
        final var node = nodeOf(root);
        while (!open.isEmpty()) {
            expand(open.remove());
        }
        return node;
    }

    // Each goal of all searches, in the order of its creation.
    @VisibleForTesting
    Collection<GoalNode> nodes() {
        return table.values().stream().sorted(comparingInt(GoalNode::getNumber)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    GoalNode nodeOf(final GoalKey goal) {
        final var known = table.get(goal);
        if (known != null) {
            return known;
        }
        final var node = new GoalNode(table.size(), goal);
        table.put(goal, node);
        open.add(node);
        return node;
    }

    @VisibleForTesting
    void expand(final GoalNode node) {
        if (node.getGoal().getPath().isEmpty()) {
            final var offers = strategies.stream()
                    .flatMap(strategy -> offers(node, strategy))
                    .collect(toUnmodifiableList());
            structure.select(node.getGoal(), offers, node.getRefusals()::add).forEach(offer -> weigh(node, offer));
        } else {
            strategies.forEach(strategy -> askReads(node, strategy));
        }
    }

    // The rules that one strategy offers. Its refusals belong to the goal, whatever rule is used.
    @VisibleForTesting
    Stream<Structure.Offer> offers(final GoalNode node, final ExpansionStrategy strategy) {
        final var offers = Stream.<Structure.Offer>builder();
        strategy.rules(node.getGoal(), ctx)
                .forEach(answer -> answer.match(
                        rule -> offers.add(new Structure.Offer(strategy.getClass(), rule)), node.getRefusals()::add));
        return offers.build()
                .filter(offer -> limits.permitsWeight(
                        offer.getStrategy(), offer.getRule().getWeight()));
    }

    // One segment of the source path, read from the source of the goal.
    @VisibleForTesting
    void askReads(final GoalNode node, final ExpansionStrategy strategy) {
        final var goal = node.getGoal();
        goal.source().ifPresent(parent -> strategy.reads(parent, goal.getPath().get(0), ctx)
                .filter(read -> limits.permitsWeight(strategy.getClass(), read.getWeight()))
                .forEach(read -> landRead(node, strategy, read)));
    }

    @VisibleForTesting
    void weigh(final GoalNode node, final Structure.Offer offer) {
        admission
                .refusalOf(node.getGoal(), offer.getRule())
                .ifPresentOrElse(node.getRefusals()::add, () -> admit(node, offer));
    }

    @VisibleForTesting
    void admit(final GoalNode node, final Structure.Offer offer) {
        final var goal = node.getGoal();
        final var rule = offer.getRule();
        if (admission.applies(goal, rule) && limits.permitsDepth(goal, offer.getStrategy(), rule)) {
            final var operands = rule.getPremises().stream()
                    .map(premise -> new Operand(premise, needed(goal, rule, premise)))
                    .collect(toUnmodifiableList());
            land(node, offer.getStrategy(), rule, operands);
        }
    }

    @VisibleForTesting
    Optional<GoalNode> needed(final GoalKey goal, final Rule rule, final Premise premise) {
        return goals.premiseGoal(goal, rule, premise).map(this::nodeOf);
    }

    // An accessor is a rule with the parent as it is, and one more operand for the rest of the path.
    @VisibleForTesting
    void landRead(final GoalNode node, final ExpansionStrategy strategy, final Read read) {
        final var goal = node.getGoal();
        final var rest = nodeOf(goals.after(goal, read));
        final var parent = source(requireNonNull(goal.source().orElse(null)));
        final var rule = Rule.of(Rule.Kind.USE, read.getLabel(), read.getWeight(), read.getCodegen(), parent);
        land(
                node,
                strategy.getClass(),
                rule,
                List.of(
                        new Operand(parent, Optional.empty()),
                        new Operand(Premise.from(read.getResult()), Optional.of(rest))));
    }

    @VisibleForTesting
    void land(
            final GoalNode node,
            final Class<? extends ExpansionStrategy> strategy,
            final Rule rule,
            final List<Operand> operands) {
        final var landed = new RuleNode(node, strategy, rule, operands);
        node.getRules().add(landed);
        landed.needs().forEach(needed -> needed.getUsers().add(landed));
    }
}
