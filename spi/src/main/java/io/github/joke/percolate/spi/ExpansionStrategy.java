package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * A strategy answers how a source becomes a target ({@link #rules}). It sees only the question, so equal questions must
 * get equal answers.
 *
 * <p>The weight of its own rule is the only preference that a strategy can state for a conversion. The order in which
 * the strategies are asked has no effect on the plan.
 */
public interface ExpansionStrategy extends Extension {

    default Stream<? extends Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }
}
