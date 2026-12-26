package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/**
 * The code of a {@link Rule} or a {@link Read} that gives one expression: it renders the expression from the values of
 * its premises, keyed by premise name ({@link IncomingValues#byName}). A container's snippets are wrapped into
 * {@code OperationCodegen}s by the {@link Container} base; a container mapping with a lambda uses a
 * {@link ScopeCodegen} instead.
 *
 * <p>When {@link #render} chains a call onto one of its incoming values (e.g. an accessor {@code "$L.$N()"} or a
 * blocking bridge {@code "$L.block()"}), prefix that call's leading {@code .} with JavaPoet's {@code $Z} (zero-width
 * space) wrap marker, e.g. {@code "$L$Z.$N()"}. Below JavaPoet's column limit this renders identically to today's
 * output; above it, the recursive composition of many rules' rendered {@code CodeBlock}s (each spliced into the
 * next via {@code $L}) wraps gracefully at a call boundary instead of overflowing one line. A rendering that
 * prepends rather than chains (e.g. a cast {@code "($T) $L"}) has no such call to mark.
 */
public interface OperationCodegen extends Codegen {

    /** Renders the expression from the values of the premises, keyed by premise name. */
    CodeBlock render(IncomingValues inputs);
}
