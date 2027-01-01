package io.github.joke.percolate.spi.container;

import io.github.joke.percolate.spi.type.TypeUse;
import lombok.Value;

/** A type as one of the containers: the container, and the type use with its element. */
@Value
public class ContainerView {

    Container container;

    TypeUse type;

    public TypeUse element() {
        return type.argument(0);
    }

    public boolean isSequence() {
        return container instanceof Sequence;
    }

    public boolean isPresence() {
        return container instanceof Presence;
    }
}
