package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Property.optional;
import static java.lang.Character.isUpperCase;
import static java.lang.Character.toLowerCase;
import static java.util.stream.Collectors.toMap;

// The methods of a type that put one property each into an object: setters of a bean, and of a builder.
@UtilityClass
class Setters {

    private static final String SETTER_PREFIX = "set";

    // The JavaBean setters of type by the name of their property. The first one of a name counts. A static method is no
    // property, and the return type does not matter: a setter can return this.
    @VisibleForTesting
    static Map<String, ExecutableElement> of(final TypeElement type, final ResolveCtx ctx) {
        return byProperty(ctx.membersOf(type).flatMap(member -> oneArgument(member, ctx)), SETTER_PREFIX);
    }

    // The methods by the property that their name gives with the prefix, in the order of the methods.
    @VisibleForTesting
    static Map<String, ExecutableElement> byProperty(final Stream<ExecutableElement> methods, final String prefix) {
        return methods.flatMap(method -> property(method.getSimpleName().toString(), prefix).stream()
                        .map(name -> Map.entry(name, method)))
                .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first, LinkedHashMap::new));
    }

    // member as a method with one parameter that an instance has and that is not private.
    @VisibleForTesting
    static Stream<ExecutableElement> oneArgument(final Element member, final ResolveCtx ctx) {
        return Stream.of(member)
                .filter(ctx::isMethod)
                .filter(found -> !ctx.isPrivate(found) && !ctx.isStatic(found))
                .flatMap(found -> Stream.of((ExecutableElement) found)
                        .filter(method -> method.getParameters().size() == 1));
    }

    // The property that name gives: the name without the prefix, decapitalized as in JavaBeans. An empty prefix gives
    // the name itself.
    @VisibleForTesting
    static Optional<String> property(final String name, final String prefix) {
        if (prefix.isEmpty()) {
            return Optional.of(name);
        }
        return isAccessorName(name, prefix)
                ? Optional.of(decapitalize(name.substring(prefix.length())))
                : Optional.empty();
    }

    @VisibleForTesting
    static boolean isAccessorName(final String name, final String prefix) {
        return name.length() > prefix.length() && name.startsWith(prefix) && isUpperCase(name.charAt(prefix.length()));
    }

    @VisibleForTesting
    static String decapitalize(final String name) {
        if (name.length() > 1 && isUpperCase(name.charAt(1))) {
            return name;
        }
        return toLowerCase(name.charAt(0)) + name.substring(1);
    }

    // The property of setter, with the type of its parameter.
    @VisibleForTesting
    static Property propertyOf(final String name, final ExecutableElement setter, final ResolveCtx ctx) {
        final var parameter = setter.getParameters().get(0);
        return optional(name, ctx.typeUse(parameter.asType(), parameter));
    }
}
