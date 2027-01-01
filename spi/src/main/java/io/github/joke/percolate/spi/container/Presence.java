package io.github.joke.percolate.spi.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import java.util.Objects;
import java.util.Optional;

/**
 * A container with one value or none, such as {@code Optional} or a reactive {@code Mono}. It is never opened as a
 * sequence, so an empty one never disappears from a list.
 */
public interface Presence extends Container {

    /**
     * Whether {@link #wrap} and the function of {@link #map} accept {@code null} and give an empty container for it.
     * The content of a presence type is never {@code null}.
     */
    boolean acceptsNull();

    /**
     * The code that makes a container with its value. A code that creates a different class with a diamond, such as
     * {@code new BoxImpl<>(…)} for a {@code Box}, must be {@link Codegen#inferred}.
     */
    Codegen wrap();

    /**
     * The code that makes a container with its value, or an empty one if the value is {@code null}. As for
     * {@link #wrap}, a code that creates a different class with a diamond must be {@link Codegen#inferred}.
     */
    Codegen ofNullable();

    /** The code that gives the value of its container or {@code null}, or empty if it cannot be read without blocking. */
    default Optional<Codegen> valueOrNull() {
        return Optional.empty();
    }

    /** The code that gives its container as a {@code java.util.Optional}, or empty if it cannot be given as one. */
    default Optional<Codegen> asOptional() {
        return Optional.empty();
    }

    /**
     * The code that gives its container, or a container with {@code value} if it is empty. {@code value} is not
     * {@code null}, and it reads its premises by name. Empty if this presence type cannot express it: a
     * {@code defaultValue} for a target of this type is then an error.
     */
    default Optional<Codegen> withDefault(final Codegen value) {
        return valueOrNull().map(read -> wrap().after(code ->
                CodeBlock.of("$T.requireNonNullElse($L, $L)", Objects.class, read.render(code), value.render(code))));
    }

    /** The code that gives its value, a container of the type {@code other}, as this container. */
    default Codegen adopt(final Presence other) {
        return ofNullable().after(other.valueOrNull().orElseThrow());
    }

    /** The code that applies the only body of the step to the value of its container. */
    default Codegen map() {
        return code -> CodeBlock.of("$L$Z.map($L)", code.value(), code.body().lambda());
    }

    /** As {@link #map}, for a body that gives a container of this type. */
    default Codegen flatMap() {
        return code ->
                CodeBlock.of("$L$Z.flatMap($L)", code.value(), code.body().lambda());
    }
}
