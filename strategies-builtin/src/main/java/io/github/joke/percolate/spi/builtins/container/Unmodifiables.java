package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.CodeBlock.join;
import static java.util.stream.Collectors.toUnmodifiableList;

// The wrapper of Collections for a target that is marked as unmodifiable (design D5 of change
// add-unmodifiable-collections). A type without a wrapper is created as without the mark.
class Unmodifiables {

    // By name, because SequencedMap and its wrapper exist only from Java 21.
    private static final Map<String, String> WRAPPERS = Map.of(
            "java.util.List", "unmodifiableList",
            "java.util.Set", "unmodifiableSet",
            "java.util.Collection", "unmodifiableCollection",
            "java.util.Map", "unmodifiableMap",
            "java.util.SequencedMap", "unmodifiableSequencedMap",
            "java.util.SortedMap", "unmodifiableSortedMap",
            "java.util.NavigableMap", "unmodifiableNavigableMap");

    private final Wildcards wildcards = new Wildcards();

    // Whether the code for this target is wrapped.
    @VisibleForTesting
    boolean isWrapped(final TypeUse target, final ResolveCtx ctx) {
        return wrapper(target, ctx).isPresent();
    }

    // value as a result that refuses each change, if the target says so and has a wrapper.
    @VisibleForTesting
    CodeBlock applied(final TypeUse target, final CodeBlock value, final ResolveCtx ctx) {
        return wrapper(target, ctx)
                .map(name -> CodeBlock.of("$T.$L$L($L)", Collections.class, typeArguments(target, ctx), name, value))
                .orElse(value);
    }

    @VisibleForTesting
    Optional<String> wrapper(final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(target)
                .filter(TypeUse::isUnmodifiable)
                .flatMap(use -> ctx.asTypeElement(use.getType()))
                .map(element -> WRAPPERS.get(element.getQualifiedName().toString()));
    }

    // The type arguments of the target as the code writes them, or nothing for a raw type.
    @VisibleForTesting
    CodeBlock typeArguments(final TypeUse target, final ResolveCtx ctx) {
        final var arguments = target.getArguments().stream()
                .map(argument -> CodeBlock.of(
                        "$T", wildcards.targetContent(argument, ctx).getType()))
                .collect(toUnmodifiableList());
        return arguments.isEmpty() ? CodeBlock.of("") : CodeBlock.of("<$L>", join(arguments, ", "));
    }
}
