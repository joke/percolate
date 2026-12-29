package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import javax.lang.model.type.TypeMirror;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Modifiability.UNMODIFIABLE;

// The containers that percolate copies, and the code of each copy (design D5 of change element-nullness): each
// Sequence that states a copy, and Collection and Map. ContainerCopy makes an offer for
// them and DirectAssign makes none, so a value of such a type has exactly one of the two offers. Each copy
// keeps the order of the source. A copy for a target that is marked as unmodifiable is wrapped.
// A sorted or sequenced map is passed on without a mark. It is copied if the source or the target is marked as
// unmodifiable (design D5 of change add-unmodifiable-collections).
//
@UtilityClass
public class ContainerCopies {

    private static final Map<String, Class<?>> COPIES = Map.of(
            "java.util.Collection", ArrayList.class,
            "java.util.Map", LinkedHashMap.class);

    private static final Map<String, Class<?>> MARKED_COPIES = Map.of(
            "java.util.SequencedMap", LinkedHashMap.class,
            "java.util.SortedMap", TreeMap.class,
            "java.util.NavigableMap", TreeMap.class);

    // Whether the source itself is the value of a target that is marked as unmodifiable: both have the same type, and
    // the source never changes. Only where a copy would be wrapped, so a mark at another type, such as an array, has no
    // effect.
    public static boolean isPassedOn(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return source.getModifiability() == UNMODIFIABLE
                && source.equals(target.withNullness(source.getNullness()))
                && new Unmodifiables().isWrapped(target, ctx);
    }

    // The code that copies a value of type, or empty if percolate passes on such a value.
    public static Optional<UnaryOperator<CodeBlock>> copyCode(
            final TypeMirror type, final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return ctx.containers().stream()
                .filter(container -> container instanceof Sequence && ctx.isContainer(type, container))
                .findFirst()
                .<UnaryOperator<CodeBlock>>flatMap(sequence -> ((Sequence) sequence)
                        .copy(CodeBlock.of(""), target, ctx)
                        .map(probe -> value ->
                                ((Sequence) sequence).copy(value, target, ctx).orElseThrow()))
                .or(() -> ctx.asTypeElement(type)
                        .flatMap(element -> mapCopy(element.getQualifiedName().toString(), source, target, ctx))
                        .map(copy -> value ->
                                new Unmodifiables().applied(target, CodeBlock.of("new $T<>($L)", copy, value), ctx)));
    }

    // The class that copies a Collection or a map of the type with this name.
    @VisibleForTesting
    static Optional<Class<?>> mapCopy(
            final String name, final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return Optional.<Class<?>>ofNullable(COPIES.get(name))
                .or(() -> Optional.<Class<?>>ofNullable(MARKED_COPIES.get(name))
                        .filter(copy -> source.isUnmodifiable() || new Unmodifiables().isWrapped(target, ctx)));
    }
}
