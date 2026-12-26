package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.Optional;

/**
 * A container with any number of elements in an order, such as {@code List}, an array, {@code Stream} or a reactive
 * {@code Flux}. Percolate maps a sequence element by element: it {@link #open opens} the source into its
 * {@link #intermediate}, maps the elements there, and {@link #close closes} the result into the target.
 *
 * <p>Code that chains a call onto its operand should put JavaPoet's {@code $Z} before the leading dot, so that a long
 * pipeline can wrap there.
 */
public interface Sequence extends Container {

    /**
     * The qualified name of the type on which the elements are mapped, such as {@code java.util.stream.Stream}. It has
     * a method {@code map} that takes a function.
     */
    String intermediate();

    /** The elements of {@code sequence} as the intermediate type. */
    default CodeBlock open(final CodeBlock sequence) {
        return sequence;
    }

    /**
     * The sequence of the type {@code target} with the {@code elements} of an intermediate, or empty if this sequence
     * cannot be made from {@code intermediate}.
     */
    Optional<CodeBlock> close(String intermediate, CodeBlock elements, TypeUse target, ResolveCtx ctx);

    /** A sequence with the one element {@code value}, which has the type {@code element}. */
    CodeBlock wrap(CodeBlock value, TypeUse element, ResolveCtx ctx);

    /** A copy of {@code sequence}, or empty if percolate passes such a value on. */
    default Optional<CodeBlock> copy(final CodeBlock sequence) {
        return Optional.empty();
    }

    /** Whether an element can be {@code null}. */
    default boolean acceptsNullElements() {
        return true;
    }
}
