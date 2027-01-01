package io.github.joke.percolate.spi.construction;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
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

    /**
     * Why {@code target} does not have this form, such as {@code it has no builder}, for the text of an error.
     * percolate asks only if no form applies to the type. Equal texts appear one time.
     */
    default Optional<String> unavailable(final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
