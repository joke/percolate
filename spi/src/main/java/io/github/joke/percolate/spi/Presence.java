package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.Optional;

/**
 * A container with one value or none, such as {@code Optional} or a reactive {@code Mono}. It is never opened as a
 * sequence, so an empty one never disappears from a list.
 */
public interface Presence extends Container {

    /**
     * {@link Nullability#NULLABLE} if {@link #wrap} and the function of {@link #map} accept {@code null} and give an
     * empty container for it, else {@link Nullability#NON_NULL}.
     */
    Nullability contentNullness();

    /** A container with {@code value}. */
    CodeBlock wrap(CodeBlock value);

    /** A container with {@code value}, or an empty one if it is {@code null}. */
    CodeBlock ofNullable(CodeBlock value);

    /** The value of {@code container} or {@code null}, or empty if it cannot be read without blocking. */
    default Optional<CodeBlock> valueOrNull(final CodeBlock container) {
        return Optional.empty();
    }

    /** {@code container} as a {@code java.util.Optional}, or empty if it cannot be given as one. */
    default Optional<CodeBlock> asOptional(final CodeBlock container) {
        return Optional.empty();
    }

    /** {@code value}, a container of the type {@code other}, as this container. */
    default CodeBlock adopt(final Presence other, final CodeBlock value) {
        return ofNullable(other.valueOrNull(value).orElseThrow());
    }

    /** {@code container} with {@code body} applied to its value, which has the name {@code variable}. */
    default CodeBlock map(final CodeBlock container, final String variable, final CodeBlock body) {
        return CodeBlock.of("$L$Z.map($N -> $L)", container, variable, body);
    }

    /** As {@link #map}, for a {@code body} that gives a container of this type. */
    default CodeBlock flatMap(final CodeBlock container, final String variable, final CodeBlock body) {
        return CodeBlock.of("$L$Z.flatMap($N -> $L)", container, variable, body);
    }
}
