package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.TypeUse;
import lombok.Value;
import lombok.With;

// A parameter of a mapper method. A source path and an ambient premise read it by its
// published name.
@Value
public class Input {
    String parameter;
    String name;

    @With
    TypeUse type;

    boolean ambient;
}
