package io.github.joke.percolate.spi.method;

import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.Value;

/** One parameter of a method that percolate can call. */
@Value
public class CallParameter {

    /** The name in the declaration of the method. */
    String name;

    /** The type, with its nullness. */
    TypeUse type;

    /** The name of the inherited value that the parameter takes, or empty. */
    Optional<String> key;
}
