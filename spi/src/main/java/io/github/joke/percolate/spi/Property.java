package io.github.joke.percolate.spi;

import java.util.List;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Value;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;
import static lombok.AccessLevel.PRIVATE;

/** One property of a {@link Shape}: a value that a form of construction can put into the object. */
@Value
@AllArgsConstructor(access = PRIVATE)
public class Property {

    String name;
    TypeUse type;

    /** Whether the object cannot be made without it. An author cannot leave such a property out. */
    boolean mandatory;

    /** Whether a mapping is complete only with a supply for it, or with its name in {@code @Ignore}. */
    boolean demanded;

    /**
     * The other types that the class accepts for this property, such as the parameter of a second setter. The engine
     * selects one type by the type of the source, and gives the property with that type to {@link Shape#rule}.
     */
    List<TypeUse> overloads;

    public static Property required(final String name, final TypeUse type) {
        return new Property(name, type, true, true, List.of());
    }

    public static Property optional(final String name, final TypeUse type) {
        return new Property(name, type, false, true, List.of());
    }

    /**
     * A value that the form accepts but that is no property of the class, such as the method of a builder that adds one
     * element. An author can supply it, and nothing asks for it.
     */
    public static Property extra(final String name, final TypeUse type) {
        return new Property(name, type, false, false, List.of());
    }

    /** This property with the other types that the class accepts for it. */
    public Property overloaded(final List<TypeUse> others) {
        return new Property(name, type, mandatory, demanded, List.copyOf(others));
    }

    /** This property with one type only. */
    public Property as(final TypeUse selected) {
        return new Property(name, selected, mandatory, demanded, List.of());
    }

    /** Each type that the class accepts for this property. */
    public List<TypeUse> types() {
        return concat(Stream.of(type), overloads.stream()).collect(toUnmodifiableList());
    }
}
