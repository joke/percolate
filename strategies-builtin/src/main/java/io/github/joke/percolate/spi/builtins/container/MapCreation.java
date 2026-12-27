package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static javax.lang.model.element.ElementKind.CLASS;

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
    Optional<Created> of(final TypeUse target, final TypeMirror key, final ResolveCtx ctx) {
        return ctx.asTypeElement(target.getType()).flatMap(element -> of(target, element, key, ctx));
    }

    @VisibleForTesting
    Optional<Created> of(final TypeUse target, final TypeElement element, final TypeMirror key, final ResolveCtx ctx) {
        final var name = element.getQualifiedName().toString();
        final var implementation = Optional.ofNullable(INTERFACES.get(name));
        if (implementation.isPresent()) {
            return implementation.map(found -> new Created(found.getCanonicalName(), CodeBlock.of("$T::new", found)));
        }
        if (ENUM_MAP.equals(name)) {
            return enumMap(key, ctx);
        }
        return Optional.of(element)
                .filter(found -> found.getKind() == CLASS && hasNoArgConstructor(target, ctx))
                .map(found -> new Created(name, CodeBlock.of("$T::new", ctx.erasure(target.getType()))));
    }

    // An EnumMap needs the class of its key, which a type variable does not name.
    @VisibleForTesting
    Optional<Created> enumMap(final TypeMirror key, final ResolveCtx ctx) {
        return Optional.of(key)
                .filter(ctx::isDeclared)
                .map(found -> new Created(
                        ENUM_MAP, CodeBlock.of("() -> new $T<>($T.class)", EnumMap.class, ctx.erasure(found))));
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
