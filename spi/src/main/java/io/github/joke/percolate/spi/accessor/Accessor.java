package io.github.joke.percolate.spi.accessor;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.stream.Stream;

/**
 * Reads one segment of a source path from a parent type, such as with a getter, a method or a field.
 *
 * <p>An accessor describes only the read of a present object. percolate reads from a parent that can be absent only if
 * the object is present, so an accessor contains no code for an absent one.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}.
 */
public interface Accessor extends Extension {

    /** How {@code segment} is read from {@code parent}, or nothing if this accessor cannot read it. */
    Stream<Read> accessors(TypeUse parent, String segment, ResolveCtx ctx);

    /** The segments that {@link #accessors} answers for {@code parent}, for the error about an unknown name. */
    default Stream<String> segments(final TypeUse parent, final ResolveCtx ctx) {
        return Stream.empty();
    }
}
