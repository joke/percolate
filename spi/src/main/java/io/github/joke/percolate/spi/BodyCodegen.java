package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/**
 * The code of a {@link Rule} that renders a <b>complete method body</b> (a statement sequence — e.g. a classic
 * {@code switch} statement ending in a {@code return}) rather than an expression. A sibling of
 * {@link OperationCodegen}: the engine renders it verbatim as the body (see the {@code code-generation} capability)
 * and makes no code-generation choice of its own.
 *
 * <p>Statements have no place inside an expression. Where the result is a part of a larger expression, the engine
 * renders them as the body of a helper method of the generated class and calls it.
 */
public interface BodyCodegen extends Codegen {

    /** Renders the complete method body from {@code context}. */
    CodeBlock render(BodyRenderContext context);
}
