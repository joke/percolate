package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.TypeUse;
import lombok.Value;
import lombok.With;

// A parameter of a mapper method. A source path reads it by its parameter name, and an ambient premise by its
// published name.
@Value
public class Input {
    String parameter;
    String name;

    @With
    TypeUse type;

    boolean ambient;
}
