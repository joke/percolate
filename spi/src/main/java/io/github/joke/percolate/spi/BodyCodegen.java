package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/**
 * The code of a {@link Rule} that renders a <b>complete method body</b> (a statement sequence — e.g. a classic
 * {@code switch} statement ending in a {@code return}) rather than an expression. A sibling of
 * {@link OperationCodegen}: the engine renders it verbatim as the body (see the {@code code-generation} capability)
 * and makes no code-generation choice of its own.
 *
 * <p>A {@code BodyCodegen} can stand only at the return value of a method: statements have no place inside an
 * expression.
 */
public interface BodyCodegen extends Codegen {

    /** Renders the complete method body from {@code context}. */
    CodeBlock render(BodyRenderContext context);
}
