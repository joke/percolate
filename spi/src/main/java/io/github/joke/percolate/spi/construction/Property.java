package io.github.joke.percolate.spi.construction;

import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;

import static io.github.joke.percolate.spi.Subjects.none;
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

    /** Where the class declares it. It only places the text of an error. */
    @EqualsAndHashCode.Exclude
    Subject subject;

    public static Property required(final String name, final TypeUse type) {
        return new Property(name, type, true, true, List.of(), none());
    }

    public static Property optional(final String name, final TypeUse type) {
        return new Property(name, type, false, true, List.of(), none());
    }

    /**
     * A value that the form accepts but that is no property of the class, such as the method of a builder that adds one
     * element. An author can supply it, and nothing asks for it.
     */
    public static Property extra(final String name, final TypeUse type) {
        return new Property(name, type, false, false, List.of(), none());
    }

    /** This property with the other types that the class accepts for it. */
    public Property overloaded(final List<TypeUse> others) {
        return new Property(name, type, mandatory, demanded, List.copyOf(others), subject);
    }

    /** This property with one type only. */
    public Property as(final TypeUse selected) {
        return new Property(name, selected, mandatory, demanded, List.of(), subject);
    }

    /** This property with the declaration that it comes from. */
    public Property at(final Subject declaration) {
        return new Property(name, type, mandatory, demanded, overloads, declaration);
    }

    /** Each type that the class accepts for this property. */
    public List<TypeUse> types() {
        return concat(Stream.of(type), overloads.stream()).collect(toUnmodifiableList());
    }
}
