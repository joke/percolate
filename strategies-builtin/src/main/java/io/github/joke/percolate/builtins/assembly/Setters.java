package io.github.joke.percolate.builtins.assembly;

import io.github.joke.percolate.builtins.PropertyNames;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.construction.Property.optional;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;

// The methods of a type that put one property each into an object: setters of a bean, and of a builder.
@UtilityClass
class Setters {

    private static final String SETTER_PREFIX = "set";

    // The JavaBean setters of type by the name of their property, with each type that one accepts. A static method is
    // no
    // property, and the return type does not matter: a setter can return this.
    @VisibleForTesting
    static Map<String, List<Member>> of(final TypeUse type, final ResolveCtx ctx) {
        return byProperty(
                ctx.members(type).filter(Setters::takesOne), name -> PropertyNames.property(name, SETTER_PREFIX));
    }

    // The methods by the property that their name gives, in the order of the methods. Two methods of a property with
    // one parameter type are one setter.
    @VisibleForTesting
    static Map<String, List<Member>> byProperty(
            final Stream<Member> methods, final Function<String, Optional<String>> property) {
        final var found = methods.flatMap(
                        method -> property.apply(method.getName()).stream().map(name -> Map.entry(name, method)))
                .collect(groupingBy(
                        Map.Entry::getKey, LinkedHashMap::new, mapping(Map.Entry::getValue, toUnmodifiableList())));
        found.replaceAll((name, setters) -> distinct(setters));
        return found;
    }

    @VisibleForTesting
    static List<Member> distinct(final List<Member> setters) {
        return setters.stream()
                .collect(toMap(Setters::accepted, setter -> setter, (first, second) -> first, LinkedHashMap::new))
                .values()
                .stream()
                .collect(toUnmodifiableList());
    }

    // member as a method with one parameter that an instance has.
    @VisibleForTesting
    static boolean takesOne(final Member member) {
        return member.isMethod() && !member.isStatic() && member.getParameters().size() == 1;
    }

    // The type that a method with one parameter accepts.
    @VisibleForTesting
    static TypeUse accepted(final Member method) {
        return method.getParameters().get(0).getType();
    }

    // The setter of the property that accepts exactly its type.
    @VisibleForTesting
    static Member accepting(final Map<String, List<Member>> byProperty, final Property property) {
        return byProperty.entrySet().stream()
                .filter(entry -> entry.getKey().equals(property.getName()))
                .flatMap(entry -> entry.getValue().stream())
                .filter(setter -> accepted(setter).equals(property.getType()))
                .findFirst()
                .orElseThrow();
    }

    // The property of the setters of one name, with the types that they accept.
    @VisibleForTesting
    static Property propertyOf(final String name, final List<Member> setters) {
        final var types = setters.stream().map(Setters::accepted).collect(toUnmodifiableList());
        return optional(name, types.get(0))
                .overloaded(types.subList(1, types.size()))
                .at(Subjects.of(setters.get(0).getElement(), null, null));
    }
}
