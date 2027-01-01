package io.github.joke.percolate.builtins.container;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.TypeUse;
import javax.lang.model.type.WildcardType;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.type.TypeKind.WILDCARD;

// What code writes in place of the wildcards of a container or a map, because it cannot create such a type, and it
// cannot put a value into one.
class Wildcards {

    // The type with each wildcard argument replaced by its bound.
    @VisibleForTesting
    TypeUse writable(final TypeUse target, final ResolveCtx ctx) {
        if (target.getArguments().stream().noneMatch(argument -> isWildcard(argument, ctx))) {
            return target;
        }
        final var arguments = target.getArguments().stream()
                .map(argument -> targetContent(argument, ctx))
                .collect(toUnmodifiableList());
        return ctx.withArguments(target, arguments.toArray(TypeUse[]::new));
    }

    @VisibleForTesting
    boolean isWildcard(final TypeUse use, final ResolveCtx ctx) {
        return ctx.kind(use) == WILDCARD;
    }

    // What can be read from a part of a source: Object for a part that names no upper bound.
    @VisibleForTesting
    TypeUse sourceContent(final TypeUse use, final ResolveCtx ctx) {
        if (!isWildcard(use, ctx)) {
            return use;
        }
        return ((WildcardType) use.getType()).getExtendsBound() == null ? object(use, ctx) : use.argument(0);
    }

    // What can be put into a part of a target: the bound, or Object without one.
    @VisibleForTesting
    TypeUse targetContent(final TypeUse use, final ResolveCtx ctx) {
        if (!isWildcard(use, ctx)) {
            return use;
        }
        return use.getArguments().isEmpty() ? object(use, ctx) : use.argument(0);
    }

    @VisibleForTesting
    TypeUse object(final TypeUse wildcard, final ResolveCtx ctx) {
        return ctx.typeNamed("java.lang.Object").orElseThrow().withNullness(wildcard.getNullness());
    }
}
