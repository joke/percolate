package io.github.joke.percolate.spi;

import lombok.Value;

/** One property of a {@link Shape}: a value that a form of construction can put into the object. */
@Value
public class Property {

    String name;
    TypeUse type;

    /** Whether the object cannot be made without it. An author cannot leave such a property out. */
    boolean mandatory;

    /** Whether a mapping is complete only with a supply for it, or with its name in {@code @Unset}. */
    boolean demanded;

    public static Property required(final String name, final TypeUse type) {
        return new Property(name, type, true, true);
    }

    public static Property optional(final String name, final TypeUse type) {
        return new Property(name, type, false, true);
    }

    /**
     * A value that the form accepts but that is no property of the class, such as the method of a builder that adds one
     * element. An author can supply it, and nothing asks for it.
     */
    public static Property extra(final String name, final TypeUse type) {
        return new Property(name, type, false, false);
    }
}
