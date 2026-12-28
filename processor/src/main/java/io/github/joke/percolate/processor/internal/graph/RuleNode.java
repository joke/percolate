package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.processor.model.FieldReceiver;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Subject;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Cost.finite;
import static io.github.joke.percolate.spi.Subjects.none;

// One way to reach a goal: the AND node of the graph. The strategy is a part of its identity (design D6 of change
// conversion-goals): two strategies with the same rule give two nodes, and with equal cost these are an ambiguity.
@Getter
@AllArgsConstructor
public final class RuleNode {

    private final GoalNode goal;
    private final Class<? extends ExpansionStrategy> strategy;
    private final Rule rule;

    // One for each premise, in the same order. An accessor has one more, for the rest of the path.
    private final List<Operand> operands;

    // Where the member that an accessor reads is declared, or none for each other rule.
    private final Subject subject;

    public RuleNode(
            final GoalNode goal,
            final Class<? extends ExpansionStrategy> strategy,
            final Rule rule,
            final List<Operand> operands) {
        this(goal, strategy, rule, operands, none());
    }

    public Stream<GoalNode> needs() {
        return operands.stream().map(Operand::getGoal).flatMap(Optional::stream);
    }

    public boolean isReached() {
        return needs().allMatch(GoalNode::isReached);
    }

    // A rule that uses one goal two times pays for it two times.
    public Cost cost() {
        final var own = finite(rule.isPartial() ? 1 : 0, rule.getWeight(), origin());
        return needs().map(GoalNode::getCost).reduce(own, Cost::plus);
    }

    // The position in uses of the called type, or 0.
    @VisibleForTesting
    int origin() {
        return rule.getCall()
                .map(MethodCandidate::getReceiver)
                .filter(FieldReceiver.class::isInstance)
                .map(receiver -> ((FieldReceiver) receiver).getPosition())
                .orElse(0);
    }
}
