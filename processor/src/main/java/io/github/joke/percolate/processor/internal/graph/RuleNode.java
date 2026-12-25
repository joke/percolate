package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.processor.model.FieldReceiver;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Weights;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// One way to reach a goal: the AND node of the graph. The strategy is a part of its identity (design D6 of change
// conversion-goals): two strategies with the same rule give two nodes, and with equal cost these are an ambiguity.
@Getter
@RequiredArgsConstructor
public final class RuleNode {

    private final GoalNode goal;
    private final Class<? extends ExpansionStrategy> strategy;
    private final Rule rule;

    // One for each premise, in the same order. An accessor has one more, for the rest of the path.
    private final List<Operand> operands;

    public Stream<GoalNode> needs() {
        return operands.stream().map(Operand::getGoal).flatMap(Optional::stream);
    }

    public boolean isReached() {
        return needs().allMatch(GoalNode::isReached);
    }

    // A rule that uses one goal two times pays for it two times.
    public Cost cost() {
        final var own = Cost.finite(rule.isPartial() ? 1 : 0, weight(), origin());
        return needs().map(GoalNode::getCost).reduce(own, Cost::plus);
    }

    int weight() {
        final var isConversion =
                rule.getWeight() > Weights.NOOP && goal.getGoal().getPath().isEmpty();
        return isConversion && goal.getGoal().isArgument() ? rule.getWeight() + Weights.TIE_BREAK : rule.getWeight();
    }

    // The position in uses of the called type, or 0.
    int origin() {
        return rule.getCall()
                .map(MethodCandidate::getReceiver)
                .filter(FieldReceiver.class::isInstance)
                .map(receiver -> ((FieldReceiver) receiver).getPosition())
                .orElse(0);
    }
}
