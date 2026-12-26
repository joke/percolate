package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * The sole strategy-author interface. A strategy answers some of four questions: how does this source become this
 * target ({@link #rules}), how is this type built ({@link #shapes}), what does this segment of a source path give
 * ({@link #reads}), and which segments does a type have ({@link #properties}). It sees only the question, so equal
 * questions must get equal answers.
 *
 * <p>The weight of its own rule is the only preference that a strategy can state for a conversion. The order in which
 * the strategies are asked has no effect on the plan.
 */
public interface ExpansionStrategy {

    default Stream<? extends Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }

    /** How the class of {@code target} is built, or nothing if it has no form that this strategy knows. */
    default Stream<Shape> shapes(final TypeUse target, final ResolveCtx ctx) {
        return Stream.empty();
    }

    default Stream<Read> reads(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return Stream.empty();
    }

    /** The segments that {@link #reads} answers for {@code parent}, for the text of an error about an unknown name. */
    default Stream<String> properties(final TypeUse parent, final ResolveCtx ctx) {
        return Stream.empty();
    }

    /** The compiler options that this strategy reads, each with the values that it takes. */
    default Stream<CompilerOption> options() {
        return Stream.empty();
    }
}
