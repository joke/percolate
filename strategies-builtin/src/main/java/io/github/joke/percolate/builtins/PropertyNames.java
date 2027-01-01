package io.github.joke.percolate.builtins;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.Member;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Character.isUpperCase;
import static java.lang.Character.toLowerCase;
import static java.lang.Character.toUpperCase;
import static javax.lang.model.type.TypeKind.BOOLEAN;

// How the name of a method and the name of a property belong to each other, as in JavaBeans. The two directions are
// not the reverse of each other: the getter of the path segment Name is getName(), which is listed as name.
@UtilityClass
public class PropertyNames {

    // The property that name gives: the name without the prefix, decapitalized. An empty prefix gives the name itself.
    public static Optional<String> property(final String name, final String prefix) {
        if (prefix.isEmpty()) {
            return Optional.of(name);
        }
        return isPrefixed(name, prefix) ? Optional.of(decapitalize(name.substring(prefix.length()))) : Optional.empty();
    }

    // The property that method reads if it is a getter: getX(), or isX() with a boolean result. Only the name and the
    // result are asked about, so the caller selects the methods that can be a getter at all.
    public static Optional<String> getterProperty(final Member method, final ResolveCtx ctx) {
        final var name = method.getName();
        return property(name, "get").or(() -> property(name, "is").filter(property -> isBoolean(method, ctx)));
    }

    // Whether the result of method is a boolean or a Boolean.
    public static boolean isBoolean(final Member method, final ResolveCtx ctx) {
        final var result = method.getType();
        return ctx.kind(result) == BOOLEAN || "java.lang.Boolean".equals(ctx.qualifiedName(result));
    }

    // The name of a method for property: the prefix and then the property with a capital first letter.
    public static String method(final String prefix, final String property) {
        return property.isEmpty() ? prefix : prefix + toUpperCase(property.charAt(0)) + property.substring(1);
    }

    @VisibleForTesting
    static boolean isPrefixed(final String name, final String prefix) {
        return name.length() > prefix.length() && name.startsWith(prefix) && isUpperCase(name.charAt(prefix.length()));
    }

    @VisibleForTesting
    static String decapitalize(final String name) {
        return name.length() > 1 && isUpperCase(name.charAt(1))
                ? name
                : toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
