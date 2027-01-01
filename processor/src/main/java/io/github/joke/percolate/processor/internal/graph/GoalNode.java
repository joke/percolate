package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.conversion.Decline;
import io.github.joke.percolate.spi.conversion.Refusal;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.internal.graph.Cost.INFINITE;

// One goal of the search with its answers: the OR node of the graph.
@Getter
@RequiredArgsConstructor
public final class GoalNode {

    private final int number;
    private final GoalKey goal;
    private final List<RuleNode> rules = new ArrayList<>();
    private final List<Refusal> refusals = new ArrayList<>();
    private final List<Decline> declines = new ArrayList<>();
    private final List<RuleNode> users = new ArrayList<>();

    // The cheapest rule, or nothing as long as no rule reaches the goal.
    private @Nullable RuleNode winner;

    private Cost cost = INFINITE;

    public boolean isReached() {
        return winner != null;
    }

    public void settle(final RuleNode cheapest) {
        winner = cheapest;
        cost = cheapest.cost();
    }
}
