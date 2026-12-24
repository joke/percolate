package io.github.joke.percolate.spi;

import javax.lang.model.type.TypeMirror;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Weights.EXPENSIVE;
import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.Weights.STEP;

/**
 * The questions of a strategy that uses the source of its demand directly, if the source can be a subtype of the type
 * that the strategy needs. An {@code Object} accepts each source, also a container with its elements. Such a use hides
 * the elements, and it is almost never the meaning of a mapping: a {@code List<String>} for a {@code List<Object>} means
 * a list with the same elements, and not a list that contains the list.
 */
@UtilityClass
public class Widening {

    /** More than each mapping that keeps the structure of nested containers. */
    private static final int HIDDEN = 10 * EXPENSIVE;

    /**
     * The weight for the use of the source of {@code demand} as {@code needed}. It is one step for a subtype, so a method
     * that converts the subtype wins. For a container it is much more: the mapping of a nested list must win over a list
     * that contains the inner list.
     */
    public static int weight(final ProduceDemand demand, final TypeUse needed, final ResolveCtx ctx) {
        if (!isWidened(demand, needed, ctx)) {
            return NOOP;
        }
        return hasContainer(demand, ctx) ? HIDDEN : STEP;
    }

    /** The additional weight for a method whose parameter is {@code needed}, if it hides the elements of the source. */
    public static int hidingWeight(final ProduceDemand demand, final TypeUse needed, final ResolveCtx ctx) {
        return hidesElements(demand, needed, ctx) ? HIDDEN : NOOP;
    }

    /** Whether the source of {@code demand} has elements or other parts, and {@code needed} is a supertype without them. */
    public static boolean hidesElements(final ProduceDemand demand, final TypeUse needed, final ResolveCtx ctx) {
        return needed.getArguments().isEmpty()
                && isWidened(demand, needed, ctx)
                && demand.source()
                        .filter(source -> !source.getArguments().isEmpty() || isContainer(source, ctx))
                        .isPresent();
    }

    /**
     * Whether the source of {@code demand} is a container of the JDK, and {@code needed} is a real supertype of it. A
     * source container never becomes a target.
     */
    public static boolean hidesContainer(final ProduceDemand demand, final TypeUse needed, final ResolveCtx ctx) {
        return isWidened(demand, needed, ctx) && hasContainer(demand, ctx);
    }

    /** Whether the source of {@code demand} is a real subtype of {@code needed}. The nullness of the source is ignored. */
    public static boolean isWidened(final ProduceDemand demand, final TypeUse needed, final ResolveCtx ctx) {
        return demand.source()
                .filter(source -> !ctx.isSameType(source.getType(), needed.getType()))
                .filter(source -> ctx.fits(source.withNullness(NON_NULL), needed.withNullness(NON_NULL)))
                .isPresent();
    }

    @VisibleForTesting
    static boolean hasContainer(final ProduceDemand demand, final ResolveCtx ctx) {
        return demand.source().filter(source -> isContainer(source, ctx)).isPresent();
    }

    @VisibleForTesting
    static boolean isContainer(final TypeUse use, final ResolveCtx ctx) {
        final var type = use.getType();
        return ctx.isArray(type) || ctx.isIterable(type) || isOtherContainer(type, ctx);
    }

    @VisibleForTesting
    static boolean isOtherContainer(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isOptional(type) || ctx.isStream(type) || ctx.isAssignableToNamed(type, "java.util.Map");
    }
}
