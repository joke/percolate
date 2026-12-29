package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * One form of construction, such as a constructor, setters or a builder. It says how a type is built. It sees only the
 * type, so a form does not depend on what an author declared.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}.
 */
public interface Construction extends Extension {

    /** How the class of {@code target} is built with this form, or nothing if it does not have it. */
    Stream<Shape> constructions(TypeUse target, ResolveCtx ctx);
}
