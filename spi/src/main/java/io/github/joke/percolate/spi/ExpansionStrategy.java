package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * The sole strategy-author interface. A strategy answers one of two questions and overrides <b>exactly one</b> method:
 * {@link #rules} (how does this source become this target?) or {@link #reads} (what does this segment of a source path
 * give?). It sees only the question, so equal questions must get equal answers.
 *
 * <p>The weight of its own rule is the only preference that a strategy can state. The order in which the strategies are
 * asked has no effect on the plan.
 */
public interface ExpansionStrategy {

    default Stream<? extends Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }

    default Stream<Read> reads(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return Stream.empty();
    }
}
