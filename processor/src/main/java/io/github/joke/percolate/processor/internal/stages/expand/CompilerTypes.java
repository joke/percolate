package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.nullability.Supertypes;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.TypeUse.nonNull;
import static java.util.Arrays.stream;

// The answers of the seam that the compiler gives about types.
@RequiredArgsConstructor
class CompilerTypes {

    private final Elements elements;
    private final Types types;
    private final Supertypes supertypes;

    @VisibleForTesting
    Optional<TypeUse> typeNamed(final String name, final TypeUse... arguments) {
        return Optional.ofNullable(elements.getTypeElement(name)).map(element -> applied(element, arguments));
    }

    @VisibleForTesting
    TypeUse applied(final TypeElement element, final TypeUse... arguments) {
        try {
            return nonNull(types.getDeclaredType(element, mirrors(arguments)), arguments);
        } catch (final IllegalArgumentException e) {
            throw refused(element, e, arguments);
        }
    }

    @VisibleForTesting
    TypeUse withArguments(final TypeUse type, final TypeUse... arguments) {
        final var declared = (DeclaredType) type.getType();
        final var element = (TypeElement) declared.asElement();
        try {
            return new TypeUse(
                    declaredType(declared.getEnclosingType(), element, mirrors(arguments)),
                    type.getNullness(),
                    List.of(arguments),
                    type.getModifiability());
        } catch (final IllegalArgumentException e) {
            throw refused(element, e, arguments);
        }
    }

    // The compiler does not say which type and which arguments are wrong, so the text adds them.
    @VisibleForTesting
    IllegalArgumentException refused(
            final TypeElement element, final IllegalArgumentException cause, final TypeUse... arguments) {
        return new IllegalArgumentException(element + " does not take the type arguments " + List.of(arguments), cause);
    }

    // A class inside a generic class needs the use of that class, which the compiler takes separately.
    @VisibleForTesting
    DeclaredType declaredType(final TypeMirror enclosing, final TypeElement element, final TypeMirror... arguments) {
        if (enclosing instanceof DeclaredType
                && !((DeclaredType) enclosing).getTypeArguments().isEmpty()) {
            return types.getDeclaredType((DeclaredType) enclosing, element, arguments);
        }
        return types.getDeclaredType(element, arguments);
    }

    @VisibleForTesting
    TypeMirror[] mirrors(final TypeUse... arguments) {
        return stream(arguments).map(TypeUse::getType).toArray(TypeMirror[]::new);
    }

    @VisibleForTesting
    boolean isSameType(final TypeUse a, final TypeUse b) {
        return types.isSameType(a.getType(), b.getType());
    }

    @VisibleForTesting
    boolean isAssignableType(final TypeUse a, final TypeUse b) {
        return types.isAssignable(a.getType(), b.getType());
    }

    @VisibleForTesting
    TypeUse erasure(final TypeUse type) {
        return new TypeUse(types.erasure(type.getType()), type.getNullness(), List.of(), type.getModifiability());
    }

    @VisibleForTesting
    TypeUse primitiveType(final TypeKind kind) {
        return nonNull(types.getPrimitiveType(kind));
    }

    @VisibleForTesting
    TypeUse boxed(final TypeUse primitive) {
        return nonNull(types.boxedClass((PrimitiveType) primitive.getType()).asType());
    }

    @VisibleForTesting
    TypeUse unboxed(final TypeUse wrapper) {
        return nonNull(types.unboxedType(wrapper.getType()));
    }

    @VisibleForTesting
    Optional<TypeUse> asSuper(final TypeUse use, final String name) {
        return Optional.ofNullable(elements.getTypeElement(name))
                .flatMap(supertype -> supertypes.asSuper(use, supertype));
    }
}
