package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/**
 * The code of a {@link Rule} with branches: it renders the statements that select one body for the value of the source,
 * and that return its value. The engine renders each body on its own, and this code decides how a body ends: with
 * {@code return}, with {@code yield}, or as a single expression.
 *
 * <p>As with a {@link BodyCodegen}, where the result is a part of a larger expression, the engine renders the statements
 * as the body of a helper method of the generated class and calls it.
 */
public interface BranchCodegen extends Codegen {

    /** Renders the complete method body from {@code context}. */
    CodeBlock render(BranchRenderContext context);
}
