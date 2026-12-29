package io.github.joke.percolate.spi;

import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

/**
 * A type whose content percolate can map. It is either a {@link Sequence} or a {@link Presence} type, and a strategy
 * author writes one class for each container type. The element of a container type is its first type argument, or the
 * component of an array. A raw type has no element, so percolate treats it as a plain value.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}.
 */
public interface Container extends Extension {

    /** Whether {@code type} is this container. */
    boolean matches(TypeMirror type, ResolveCtx ctx);

    /** The declaration of this container, so that a subtype of it can be used as this container. An array has none. */
    Optional<TypeElement> erasure(ResolveCtx ctx);
}
