package io.github.joke.percolate.spi.container;

import io.github.joke.percolate.spi.Extension;

/**
 * A type whose content percolate can map. It is either a {@link Sequence} or a {@link Presence} type, and an
 * author writes one class for each container type. The element of a container type is its first type argument, or the
 * component of an array. A raw type has no element, so percolate treats it as a plain value.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}.
 */
public interface Container extends Extension {

    /** The {@link #typeName} of the container of arrays, which have no declaration. */
    String ARRAY = "[]";

    /**
     * The qualified name of the type of this container, such as {@code java.util.List}, or {@link #ARRAY}. A subtype of
     * it can be used as this container.
     */
    String typeName();
}
