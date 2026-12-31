package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.spi.Place;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.container.MapLimits.Limit.COMPARABLE_KEY;
import static io.github.joke.percolate.spi.builtins.container.MapLimits.Limit.NULL_KEY;
import static io.github.joke.percolate.spi.builtins.container.MapLimits.Limit.NULL_VALUE;
import static java.util.stream.Collectors.toUnmodifiableList;

// The classes of the JDK that cannot hold each key or value. percolate creates such a class if the target says so, and
// warns about a declared content that the class refuses. For each other class, the author is responsible.
class MapLimits {

    private static final String ENUM_MAP = "EnumMap";

    private static final Map<String, Set<Limit>> LIMITS = Map.of(
            "java.util.TreeMap", Set.of(NULL_KEY, COMPARABLE_KEY),
            "java.util.concurrent.ConcurrentSkipListMap", Set.of(NULL_KEY, NULL_VALUE, COMPARABLE_KEY),
            "java.util.concurrent.ConcurrentHashMap", Set.of(NULL_KEY, NULL_VALUE),
            "java.util.Hashtable", Set.of(NULL_KEY, NULL_VALUE),
            "java.util.EnumMap", Set.of(NULL_KEY));

    // rule with a warning for each limit of the class that the declared key or value does not keep.
    @VisibleForTesting
    Rule warned(final Rule rule, final String className, final TypeUse key, final TypeUse value, final ResolveCtx ctx) {
        var warned = rule;
        for (final var text : texts(className, key, value, ctx)) {
            warned = warned.warning(text);
        }
        return warned;
    }

    // The warnings of the class, in the order of the limits.
    @VisibleForTesting
    List<Function<Place, String>> texts(
            final String className, final TypeUse key, final TypeUse value, final ResolveCtx ctx) {
        final var limits = LIMITS.getOrDefault(className, Set.of());
        final var simple = className.substring(className.lastIndexOf('.') + 1);
        return List.of(Limit.values()).stream()
                .filter(limit -> limits.contains(limit) && isBroken(limit, key, value, ctx))
                .map(limit -> text(limit, simple, key))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isBroken(final Limit limit, final TypeUse key, final TypeUse value, final ResolveCtx ctx) {
        switch (limit) {
            case NULL_KEY:
                return key.isNullable();
            case NULL_VALUE:
                return value.isNullable();
            default:
                return !isComparable(key, ctx);
        }
    }

    @VisibleForTesting
    boolean isComparable(final TypeUse key, final ResolveCtx ctx) {
        final var comparable = Optional.ofNullable(ctx.typeElementNamed("java.lang.Comparable"))
                .orElseThrow();
        return ctx.isAssignableType(key.getType(), ctx.erasure(comparable.asType()));
    }

    @VisibleForTesting
    Function<Place, String> text(final Limit limit, final String map, final TypeUse key) {
        switch (limit) {
            case NULL_KEY:
                return place -> refused(map, "key", place);
            case NULL_VALUE:
                return place -> refused(map, "value", place);
            default:
                return place ->
                        article(map) + map + " needs keys that are Comparable, but the keys of " + place.description()
                                + " have the type " + key.text()
                                + ". Use keys that are Comparable, or add a method that returns"
                                + " this map";
        }
    }

    @VisibleForTesting
    String refused(final String map, final String part, final Place place) {
        return article(map) + map + " does not accept a null " + part + ", but the " + part + "s of "
                + place.description()
                + " can be null. Remove @Nullable from the type of the " + part + ", or add a method that returns this"
                + " map";
    }

    @VisibleForTesting
    String article(final String map) {
        return ENUM_MAP.equals(map) ? "an " : "a ";
    }

    enum Limit {
        NULL_KEY,
        NULL_VALUE,
        COMPARABLE_KEY
    }
}
