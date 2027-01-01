package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.HashSet;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static javax.lang.model.type.TypeKind.ARRAY;
import static javax.lang.model.type.TypeKind.DECLARED;
import static javax.lang.model.type.TypeKind.WILDCARD;

// How deeply a type is nested: 1 for a type without parts, and one more than its deepest part else.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class TypeDepth {

    private final Types types;

    // The depth of the type as it is written.
    @VisibleForTesting
    int of(final TypeUse type) {
        return 1 + type.getArguments().stream().mapToInt(this::of).max().orElse(0);
    }

    // The depth that a declaration of the type names. A supertype can name deeper types than the type shows: Rows is
    // written without parts and extends ArrayList<List<Integer>>.
    @VisibleForTesting
    int declared(final TypeUse type) {
        return Math.max(of(type), reach(type.getType(), Set.of()));
    }

    @VisibleForTesting
    int reach(final TypeMirror type, final Set<Element> followed) {
        final var kind = type.getKind();
        if (kind == ARRAY) {
            return 1 + reach(((ArrayType) type).getComponentType(), followed);
        }
        if (kind == DECLARED) {
            return reachOfClass((DeclaredType) type, followed);
        }
        return kind == WILDCARD ? reachOfBound(((WildcardType) type).getExtendsBound(), followed) : 1;
    }

    @VisibleForTesting
    int reachOfBound(final @Nullable TypeMirror bound, final Set<Element> followed) {
        return bound == null ? 1 : reach(bound, followed);
    }

    // Each class is followed to its supertypes one time on a path, so that Cat extends ArrayList<Cat> ends.
    @VisibleForTesting
    int reachOfClass(final DeclaredType type, final Set<Element> followed) {
        final var written = 1
                + type.getTypeArguments().stream()
                        .mapToInt(argument -> reach(argument, followed))
                        .max()
                        .orElse(0);
        final var element = type.asElement();
        if (followed.contains(element)) {
            return written;
        }
        final var next = new HashSet<>(followed);
        next.add(element);
        return types.directSupertypes(type).stream()
                .mapToInt(supertype -> reach(supertype, next))
                .reduce(written, Math::max);
    }
}
