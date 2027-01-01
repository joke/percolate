package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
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

    // What an error says about the method, if its parameter names are unknown.
    @With
    Optional<String> unnamed;

    // The name that a source path starts with. The key of an ambient input only connects it with conversion methods.
    public String sourceName() {
        return ambient ? parameter : name;
    }

    // A key that the author wrote differs from the name of the parameter. One that is the name of a parameter is only
    // as
    // known as that name.
    public boolean isKeyKnown() {
        return unnamed.isEmpty() || !name.equals(parameter);
    }
}
