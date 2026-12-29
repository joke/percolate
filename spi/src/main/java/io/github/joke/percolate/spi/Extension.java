package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * The common supertype of all roles with which a class extends percolate, and the only service: register each extension
 * with {@code @AutoService(Extension.class)}. percolate finds the roles of a class from the interfaces that it
 * implements, and creates one instance of it for a compilation.
 *
 * <p>A class can have more than one role. Thus two roles have no method and no nested type with the same name, unless it
 * has the same meaning in both.
 *
 * <p>An extension must not keep a type of the compiler from one question to the next, because it lives longer than a
 * processing round.
 */
public interface Extension {

    /** The compiler options that this extension reads, each with the values that it takes. */
    default Stream<CompilerOption> options() {
        return Stream.empty();
    }
}
