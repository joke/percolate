package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.TypeUse;
import lombok.Value;
import lombok.With;

// A parameter of a mapper method. A source path reads it by the name that the author sees at the parameter; an
// ambient premise selects it by its published name, which is its key.
@Value
public class Input {
    String parameter;
    String name;

    @With
    TypeUse type;

    boolean ambient;

    // The name that a source path starts with. The key of an ambient input only connects it with conversion methods.
    public String sourceName() {
        return ambient ? parameter : name;
    }
}
