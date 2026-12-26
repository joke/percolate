package io.github.joke.percolate.spi;

import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;

/** The methods of the mapper and of its used types that the generated class can call. */
public interface CallableMethods {
    /** Each method whose return type is assignable to {@code outputType}. */
    Stream<MethodCandidate> producing(TypeMirror outputType);

    /** Each method with the name {@code name}. */
    Stream<MethodCandidate> named(String name);
}
