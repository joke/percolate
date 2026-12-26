package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.function.UnaryOperator;

/**
 * The code-generation handle of a scope-owning {@link Rule} — a container element mapping (stream
 * {@code map}/{@code flatMap}, {@code Optional.map}). It weaves the container operation around the child plan
 * rendered as a per-element lambda: {@code operand} is the rendered source expression (the stream or wrapper),
 * {@code var} is the lambda parameter bound to the child param-root, and {@code body} is the rendered child
 * return-root expression. The composer holds no container syntax itself; it asks the handle to weave.
 *
 * <p>{@link #weave} chains a call onto {@code operand} (e.g. {@code "$L.map($N -> $L)"}); prefix that call's leading
 * {@code .} with JavaPoet's {@code $Z} (zero-width space) wrap marker, e.g. {@code "$L$Z.map($N -> $L)"}. Below
 * JavaPoet's column limit this renders identically to today's output; above it, the recursive composition of many
 * operations' rendered {@code CodeBlock}s (each spliced into the next via {@code $L}) wraps gracefully at a call
 * boundary instead of overflowing one line.
 */
public interface ScopeCodegen extends Codegen {

    /** Weave this scope-owning operation around {@code body}, binding the element to {@code var}. */
    CodeBlock weave(CodeBlock operand, String var, CodeBlock body);

    /**
     * A handle for a mapping that may keep its values. If {@code isSame} and the body only reads its variable, the
     * operation needs no call for the body, and {@code passed} renders it from the operand. In each other case
     * {@code otherwise} weaves it. A body of statements cannot be read in this way, so {@code isSame} must say first
     * that the element keeps its type.
     */
    static ScopeCodegen passingOn(
            final boolean isSame, final UnaryOperator<CodeBlock> passed, final ScopeCodegen otherwise) {
        // Not body.toString(): that drops the code after a wrap mark, until JavaPoet flushes it.
        return (operand, var, body) ->
                isSame && CodeBlock.of("$L\n", body).toString().equals(var + "\n")
                        ? passed.apply(operand)
                        : otherwise.weave(operand, var, body);
    }
}
