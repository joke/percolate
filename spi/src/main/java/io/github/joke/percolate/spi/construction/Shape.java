package io.github.joke.percolate.spi.construction;

import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;
import org.jspecify.annotations.Nullable;

import static java.util.Objects.requireNonNull;
import static lombok.AccessLevel.NONE;
import static lombok.AccessLevel.PRIVATE;

/**
 * How a type is built: its properties and the code that builds it. A {@link Construction} gives one for a type that has its
 * form of construction, without regard to what an author declared.
 *
 * <p>The class decides how it is built. Of the shapes of all forms, the one with the lowest {@link #getOrder()
 * order} is used for each target of the type. Two shapes with the same lowest order are an error.
 */
@Value
@AllArgsConstructor(access = PRIVATE)
public class Shape {

    /** The order of a builder. The built-in conventions use this value and the three that follow it. */
    public static final int BUILDER = 100;

    /** The order of the canonical constructor of a record. */
    public static final int RECORD = 200;

    /** The order of the only constructor with parameters, with setters for the other properties. */
    public static final int CONSTRUCTOR = 300;

    /** The order of a constructor without parameters, with setters. */
    public static final int SETTERS = 400;

    int order;

    List<Property> properties;

    /**
     * The step that builds the type from some of the properties. It has one {@link Premise#member member} premise for
     * each property that it gets. These are of {@link #properties}, each with one of its types, and they contain each
     * required one.
     */
    @Getter(NONE)
    @Nullable
    Function<List<Property>, Rule> assembly;

    /** Why the type cannot be built although it has this form, such as two constructors. */
    Optional<String> refusal;

    public static Shape of(
            final int order, final List<Property> properties, final Function<List<Property>, Rule> assembly) {
        return new Shape(order, List.copyOf(properties), assembly, Optional.empty());
    }

    /** A type that this form cannot build. The {@code reason} names what an author can do. */
    public static Shape refused(final int order, final String reason) {
        return new Shape(order, List.of(), null, Optional.of(reason));
    }

    /** The rule for the supplied properties. A refused form has none. */
    public Rule rule(final List<Property> supplied) {
        return requireNonNull(assembly, () -> refusal.orElse("")).apply(supplied);
    }
}
