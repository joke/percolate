package io.github.joke.percolate.spi.container;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.type.TypeUse;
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

    /** The code that gives the elements of its value, a sequence of this type, as the intermediate type. */
    default Codegen open() {
        return CodeContext::value;
    }

    /**
     * The code that reads its value, which has the type {@code source}, into the {@link #intermediate} of this sequence,
     * or empty if the source is opened with its own {@link #open}. A sequence that is read more than one time, such as a
     * reactive one with a second subscriber, reads a source here that can be read again. A stream can be read only one
     * time, so it is opened.
     */
    default Optional<Codegen> read(final TypeUse source, final ResolveCtx ctx) {
        return Optional.empty();
    }

    /**
     * The code that makes the sequence of the type {@code target} from its value, the elements of an intermediate, or
     * empty if this sequence cannot be made from {@code intermediate}.
     */
    Optional<Codegen> close(String intermediate, TypeUse target, ResolveCtx ctx);

    /**
     * The code that makes a sequence of the type {@code target} with one element, its value, which has the type of the
     * element of {@code target}. A code that creates a different class with a diamond, such as {@code new BoxImpl<>(…)}
     * for a {@code Box}, must be {@link Codegen#inferred}.
     */
    Codegen wrap(TypeUse target, ResolveCtx ctx);

    /**
     * The code that copies its value into a sequence that feeds {@code target}, or empty if percolate passes such a value
     * on. The type of {@code target} can be a supertype of this sequence, such as {@code Object}. A code that creates the
     * copy as a different class with a diamond, such as {@code new BoxImpl<>(…)} for a {@code Box}, must be
     * {@link Codegen#inferred}.
     */
    default Optional<Codegen> copy(final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }

    /** Whether an element can be {@code null}. */
    default boolean acceptsNullElements() {
        return true;
    }
}
