package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * A strategy answers some of two questions: how does this source become this target ({@link #rules}), and how is this
 * type built ({@link #shapes}). It sees only the question, so equal questions must get equal answers.
 *
 * <p>The weight of its own rule is the only preference that a strategy can state for a conversion. The order in which
 * the strategies are asked has no effect on the plan.
 */
public interface ExpansionStrategy extends Extension {

    default Stream<? extends Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }

    /** How the class of {@code target} is built, or nothing if it has no form that this strategy knows. */
    default Stream<Shape> shapes(final TypeUse target, final ResolveCtx ctx) {
        return Stream.empty();
    }
}
