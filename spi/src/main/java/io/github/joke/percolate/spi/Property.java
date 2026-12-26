package io.github.joke.percolate.spi;

import lombok.Value;

/** One property of a {@link Shape}: a value that a form of construction can put into the object. */
@Value
public class Property {

    String name;
    TypeUse type;

    /** Whether the object cannot be made without it. An author cannot leave such a property out. */
    boolean mandatory;

    public static Property required(final String name, final TypeUse type) {
        return new Property(name, type, true);
    }

    public static Property optional(final String name, final TypeUse type) {
        return new Property(name, type, false);
    }
}
