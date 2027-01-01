package io.github.joke.percolate.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import javax.lang.model.element.TypeElement;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.IntStream.range;
import static javax.lang.model.element.ElementKind.CLASS;
import static javax.lang.model.type.TypeKind.WILDCARD;

// How the result of a map mapping is created: a class for each map interface of the JDK, an EnumMap for the class of
// its key, and each other class with its constructor without parameters.
class MapCreation {

    // By name, because SequencedMap exists only from Java 21.
    private static final Map<String, Class<?>> INTERFACES = Map.of(
            "java.util.Map", LinkedHashMap.class,
            "java.util.SequencedMap", LinkedHashMap.class,
            "java.util.SortedMap", TreeMap.class,
            "java.util.NavigableMap", TreeMap.class,
            "java.util.concurrent.ConcurrentMap", ConcurrentHashMap.class,
            "java.util.concurrent.ConcurrentNavigableMap", ConcurrentSkipListMap.class);

    private static final String ENUM_MAP = "java.util.EnumMap";

    // How target is created, whose keys have the type key. Empty if only a method of the author can give it.
    @VisibleForTesting
    Optional<Created> of(final TypeUse target, final TypeUse key, final ResolveCtx ctx) {
        return ctx.asTypeElement(target).flatMap(element -> of(target, element, key, ctx));
    }

    @VisibleForTesting
    Optional<Created> of(final TypeUse target, final TypeElement element, final TypeUse key, final ResolveCtx ctx) {
        final var name = element.getQualifiedName().toString();
        final var implementation = Optional.ofNullable(INTERFACES.get(name));
        if (implementation.isPresent()) {
            return implementation.map(found -> new Created(found.getCanonicalName(), CodeBlock.of("$T::new", found)));
        }
        if (ENUM_MAP.equals(name)) {
            return enumMap(key, ctx);
        }
        return Optional.of(element)
                .filter(found -> found.getKind() == CLASS
                        && hasNoArgConstructor(target, ctx)
                        && acceptsWildcards(target, found, ctx))
                .map(found -> new Created(
                        name, CodeBlock.of("$T::new", ctx.erasure(target).getType())));
    }

    // No object has a wildcard as its type argument, so the code writes the bound of the wildcard, or Object. The
    // parameter of the class must accept this type.
    @VisibleForTesting
    boolean acceptsWildcards(final TypeUse target, final TypeElement element, final ResolveCtx ctx) {
        final var parameters = element.getTypeParameters();
        return range(0, target.getArguments().size())
                .filter(index -> ctx.kind(target.argument(index)) == WILDCARD)
                .allMatch(index -> parameters.get(index).getBounds().stream()
                        .allMatch(bound ->
                                accepts(ctx.typeUse(bound, parameters.get(index)), target.argument(index), ctx)));
    }

    @VisibleForTesting
    boolean accepts(final TypeUse bound, final TypeUse wildcard, final ResolveCtx ctx) {
        return ctx.isType(bound, "java.lang.Object") || satisfies(wildcard, bound, ctx);
    }

    // A wildcard without a bound is Object, which satisfies no other bound.
    @VisibleForTesting
    boolean satisfies(final TypeUse wildcard, final TypeUse bound, final ResolveCtx ctx) {
        return !wildcard.getArguments().isEmpty()
                && isPlain(bound, ctx)
                && ctx.isAssignableType(wildcard.argument(0), bound);
    }

    // A bound that names a type parameter would need the other type arguments, so only a plain one is compared.
    @VisibleForTesting
    boolean isPlain(final TypeUse bound, final ResolveCtx ctx) {
        return ctx.isDeclared(bound) && bound.getArguments().isEmpty();
    }

    // An EnumMap needs the class of an enum, which a type variable and a wildcard without a bound do not name.
    @VisibleForTesting
    Optional<Created> enumMap(final TypeUse key, final ResolveCtx ctx) {
        return Optional.of(key)
                .filter(ctx::isEnum)
                .map(found -> new Created(
                        ENUM_MAP,
                        CodeBlock.of(
                                "() -> new $T<>($T.class)",
                                EnumMap.class,
                                ctx.erasure(found).getType())));
    }

    // An abstract class has no constructor here.
    @VisibleForTesting
    boolean hasNoArgConstructor(final TypeUse target, final ResolveCtx ctx) {
        return ctx.members(target).anyMatch(this::isNoArgConstructor);
    }

    @VisibleForTesting
    boolean isNoArgConstructor(final Member member) {
        return member.isConstructor() && member.getParameters().isEmpty();
    }

    // The qualified name of the created class, and the code that the stream uses to create it.
    @Value
    static class Created {
        String className;
        CodeBlock supplier;
    }
}
