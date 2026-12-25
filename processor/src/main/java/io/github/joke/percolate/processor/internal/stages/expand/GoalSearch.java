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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

// Finds each goal that a root needs, and all rules for it. It never chooses: the cost decides later. One table and one
// work list serve the complete mapper (design D3 of change conversion-goals), so equal goals are asked one time.
@RequiredArgsConstructor
class GoalSearch {

    private final List<ExpansionStrategy> strategies;
    private final ResolveCtx ctx;
    private final GoalFactory goals;
    private final RuleAdmission admission;
    private final SearchLimits limits;

    private final Map<GoalKey, GoalNode> nodes = new LinkedHashMap<>();
    private final Deque<GoalNode> open = new ArrayDeque<>();

    // The node of root, with each goal below it expanded.
    GoalNode search(final GoalKey root) {
        final var node = nodeOf(root);
        while (!open.isEmpty()) {
            expand(open.remove());
        }
        return node;
    }

    // Each goal of all searches, in the order of its creation.
    Collection<GoalNode> nodes() {
        return List.copyOf(nodes.values());
    }

    GoalNode nodeOf(final GoalKey goal) {
        final var known = nodes.get(goal);
        if (known != null) {
            return known;
        }
        final var node = new GoalNode(nodes.size(), goal);
        nodes.put(goal, node);
        open.add(node);
        return node;
    }

    void expand(final GoalNode node) {
        if (node.getGoal().getPath().isEmpty()) {
            strategies.forEach(strategy -> askRules(node, strategy));
        } else {
            strategies.forEach(strategy -> askReads(node, strategy));
        }
    }

    void askRules(final GoalNode node, final ExpansionStrategy strategy) {
        strategy.rules(node.getGoal(), ctx).forEach(answer -> answer(node, strategy, answer));
    }

    // One segment of the source path, read from the source of the goal.
    void askReads(final GoalNode node, final ExpansionStrategy strategy) {
        final var goal = node.getGoal();
        goal.getSource()
                .ifPresent(parent -> strategy.reads(parent, goal.getPath().get(0), ctx)
                        .filter(read -> limits.permitsWeight(strategy.getClass(), read.getWeight()))
                        .forEach(read -> landRead(node, strategy, read)));
    }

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

    void admit(final GoalNode node, final ExpansionStrategy strategy, final Rule rule) {
        final var goal = node.getGoal();
        if (admission.applies(goal, rule) && limits.permitsDepth(goal, strategy.getClass(), rule)) {
            final var operands = rule.getPremises().stream()
                    .map(premise -> new Operand(premise, needed(goal, rule, premise)))
                    .collect(Collectors.toUnmodifiableList());
            land(node, strategy, rule, operands);
        }
    }

    Optional<GoalNode> needed(final GoalKey goal, final Rule rule, final Premise premise) {
        return goals.premiseGoal(goal, rule, premise).map(this::nodeOf);
    }

    // An accessor is a rule with the parent as it is, and one more operand for the rest of the path.
    void landRead(final GoalNode node, final ExpansionStrategy strategy, final Read read) {
        final var goal = node.getGoal();
        final var rest = nodeOf(goals.after(goal, read));
        final var parent =
                Premise.source(Objects.requireNonNull(goal.getSource().orElse(null)));
        final var rule = Rule.of(read.getLabel(), read.getWeight(), read.getCodegen(), parent);
        land(
                node,
                strategy,
                rule,
                List.of(
                        new Operand(parent, Optional.empty()),
                        new Operand(Premise.from(read.getResult()), Optional.of(rest))));
    }

    void land(final GoalNode node, final ExpansionStrategy strategy, final Rule rule, final List<Operand> operands) {
        final var landed = new RuleNode(node, strategy.getClass(), rule, operands);
        node.getRules().add(landed);
        landed.needs().forEach(needed -> needed.getUsers().add(landed));
    }
}
