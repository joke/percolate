package io.github.joke.percolate.spi.method;

import io.github.joke.percolate.spi.type.TypeUse;
import java.util.stream.Stream;

/** The methods of the mapper and of its used types that the generated class can call. */
public interface CallableMethods {
    /** Each method whose return type is assignable to {@code outputType}. The nullness is not compared. */
    Stream<MethodCandidate> producing(TypeUse outputType);

    /** Each method with the name {@code name}. */
    Stream<MethodCandidate> named(String name);
}
