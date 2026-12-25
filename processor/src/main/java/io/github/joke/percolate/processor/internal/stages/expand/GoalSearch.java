package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.Operand;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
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
            strategies.forEach(strategy -> askRules(node, strategy));
        } else {
            strategies.forEach(strategy -> askReads(node, strategy));
        }
    }

    @VisibleForTesting
    void askRules(final GoalNode node, final ExpansionStrategy strategy) {
        strategy.rules(node.getGoal(), ctx).forEach(answer -> answer(node, strategy, answer));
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
    void answer(final GoalNode node, final ExpansionStrategy strategy, final Answer answer) {
        if (answer instanceof Refusal) {
            node.getRefusals().add((Refusal) answer);
            return;
        }
        final var rule = (Rule) answer;
        final var goal = node.getGoal();
        if (!limits.permitsWeight(strategy.getClass(), rule.getWeight())) {
            return;
        }
        admission.refusalOf(goal, rule).ifPresentOrElse(node.getRefusals()::add, () -> admit(node, strategy, rule));
    }

    @VisibleForTesting
    void admit(final GoalNode node, final ExpansionStrategy strategy, final Rule rule) {
        final var goal = node.getGoal();
        if (admission.applies(goal, rule) && limits.permitsDepth(goal, strategy.getClass(), rule)) {
            final var operands = rule.getPremises().stream()
                    .map(premise -> new Operand(premise, needed(goal, rule, premise)))
                    .collect(toUnmodifiableList());
            land(node, strategy, rule, operands);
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
        final var rule = Rule.of(read.getLabel(), read.getWeight(), read.getCodegen(), parent);
        land(
                node,
                strategy,
                rule,
                List.of(
                        new Operand(parent, Optional.empty()),
                        new Operand(Premise.from(read.getResult()), Optional.of(rest))));
    }

    @VisibleForTesting
    void land(final GoalNode node, final ExpansionStrategy strategy, final Rule rule, final List<Operand> operands) {
        final var landed = new RuleNode(node, strategy.getClass(), rule, operands);
        node.getRules().add(landed);
        landed.needs().forEach(needed -> needed.getUsers().add(landed));
    }
}
