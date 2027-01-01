package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.type.Modifiability;
import io.github.joke.percolate.spi.type.Nullability;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.AnnotatedConstruct;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static java.util.stream.Stream.iterate;
import static javax.lang.model.type.TypeKind.TYPEVAR;
import static javax.lang.model.type.TypeKind.VOID;

// The one reader of nullness. The first rule with an answer decides (design D3 of change
// align-nullness-with-jspecify): a primitive type, the annotations of the declaration, the annotations of the type
// argument that replaces a type variable, the declaration that the content of a type is never null, the nearest mark,
// and then the default for unspecified nullness. Contradictory annotations at one place give no answer at this place.
// JSpecify makes no difference between
// @NullUnmarked and a missing mark, so both give the default. The rules apply to each part of a type.
// The same places give each part its mark for modifiability, see ModifiabilityReader.
@RequiredArgsConstructor
public final class JspecifyNullabilityResolver implements NullabilityResolver {

    private final NullabilityAnnotations annotations;
    private final Set<String> nonNullContent;
    private final Nullability unspecified;
    private final ModifiabilityReader marks = new ModifiabilityReader();

    @Override
    public TypeUse resolve(final TypeMirror type, final Element scope) {
        final var places = annotatedPlaces(type, scope);
        return new TypeUse(
                type,
                nullness(type, places, Optional.empty(), scope),
                arguments(type, writtenType(scope), Optional.empty(), scope),
                marks.read(places));
    }

    @Override
    public Optional<Nullability> annotatedNullness(final TypeMirror type) {
        return annotatedNullness(List.of(type));
    }

    @Override
    public Optional<Modifiability> annotatedModifiability(final TypeMirror type) {
        return marks.annotated(List.of(type));
    }

    // content is the nullness that the type around this one declares for its content.
    @VisibleForTesting
    Nullability nullness(
            final TypeMirror type,
            final List<List<AnnotatedConstruct>> places,
            final Optional<Nullability> content,
            final Element scope) {
        if (isNeverNull(type)) {
            return NON_NULL;
        }
        final var annotated = places.stream().map(this::annotatedNullness);
        final var marked = enclosing(scope).map(this::markedNullness);
        return concat(concat(annotated, Stream.of(content)), marked)
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(unspecified);
    }

    // The parts of type, each with the same rules. An annotation on the member itself describes only the outermost
    // type, so it is no place for a part. written is the same type as the declaration writes it, before a type variable
    // is replaced; it has no matching parts if the whole type replaces a type variable.
    @VisibleForTesting
    List<TypeUse> arguments(
            final TypeMirror type,
            final Optional<TypeMirror> written,
            final Optional<Nullability> outer,
            final Element scope) {
        final var parts = partsOf(type);
        final var content = contentOf(type, outer);
        final var writtenParts = written.map(this::partsOf)
                .filter(candidates -> candidates.size() == parts.size())
                .orElseGet(List::of);
        return range(0, parts.size())
                .mapToObj(index -> argument(
                        parts.get(index), writtenParts.stream().skip(index).findFirst(), content, scope))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    TypeUse argument(
            final TypeMirror part,
            final Optional<TypeMirror> written,
            final Optional<Nullability> content,
            final Element scope) {
        final var places = partPlaces(part, written);
        return new TypeUse(
                part,
                nullness(part, places, content, scope),
                arguments(part, written, content, scope),
                marks.read(places));
    }

    // The nullness that type declares for its parts. The bound of a wildcard is the content of the type around it.
    @VisibleForTesting
    Optional<Nullability> contentOf(final TypeMirror type, final Optional<Nullability> outer) {
        if (type instanceof WildcardType) {
            return outer;
        }
        return Optional.of(type)
                .filter(DeclaredType.class::isInstance)
                .map(declared -> ((DeclaredType) declared).asElement().toString())
                .filter(nonNullContent::contains)
                .map(name -> NON_NULL);
    }

    // Like annotatedPlaces, but for a part of a type.
    @VisibleForTesting
    List<List<AnnotatedConstruct>> partPlaces(final TypeMirror part, final Optional<TypeMirror> written) {
        if (written.isEmpty()) {
            return List.of(List.of(part));
        }
        final var declared = written.orElseThrow();
        return declared.getKind() == TYPEVAR
                ? List.of(List.of(declared), List.of(part))
                : List.of(List.of(declared, part));
    }

    // The type arguments, the component of an array, or the bound of a wildcard.
    @VisibleForTesting
    List<TypeMirror> partsOf(final TypeMirror type) {
        if (type instanceof DeclaredType) {
            return List.copyOf(((DeclaredType) type).getTypeArguments());
        }
        if (type instanceof ArrayType) {
            return List.of(((ArrayType) type).getComponentType());
        }
        return type instanceof WildcardType ? boundOf((WildcardType) type) : List.of();
    }

    @VisibleForTesting
    List<TypeMirror> boundOf(final WildcardType wildcard) {
        return Stream.of(Optional.ofNullable(wildcard.getExtendsBound()), Optional.ofNullable(wildcard.getSuperBound()))
                .flatMap(Optional::stream)
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isNeverNull(final TypeMirror type) {
        final var kind = type.getKind();
        return kind.isPrimitive() || kind == VOID;
    }

    // The places where an annotation can describe the value, in order. The annotations of one place count together. A
    // member annotation is equal to the same annotation on the member's type. Only a type variable separates the
    // declaration from the type argument, so `@NonNull T` wins over a `@Nullable` type argument.
    @VisibleForTesting
    List<List<AnnotatedConstruct>> annotatedPlaces(final TypeMirror type, final Element scope) {
        final var written = writtenType(scope);
        if (written.isEmpty()) {
            return List.of(List.of(type));
        }
        final var declared = written.orElseThrow();
        if (declared.getKind() == TYPEVAR) {
            return List.of(List.of(declared, scope), List.of(type));
        }
        return List.of(List.of(declared, scope, type));
    }

    // The type as written at scope: a method's return type, or a parameter's or field's own type.
    @VisibleForTesting
    Optional<TypeMirror> writtenType(final Element scope) {
        if (scope instanceof ExecutableElement) {
            return Optional.of(((ExecutableElement) scope).getReturnType());
        }
        return scope instanceof VariableElement ? Optional.of(scope.asType()) : Optional.empty();
    }

    // scope and each element around it, out to the module.
    @VisibleForTesting
    Stream<Element> enclosing(final Element scope) {
        return iterate(scope, Objects::nonNull, Element::getEnclosingElement);
    }

    @VisibleForTesting
    Optional<Nullability> annotatedNullness(final List<AnnotatedConstruct> place) {
        final var nullable = place.stream().anyMatch(construct -> hasAny(construct, annotations.getNullableFqns()));
        final var nonNull = place.stream().anyMatch(construct -> hasAny(construct, annotations.getNonNullFqns()));
        if (nullable == nonNull) {
            return Optional.empty();
        }
        return Optional.of(nullable ? NULLABLE : NON_NULL);
    }

    @VisibleForTesting
    Optional<Nullability> markedNullness(final Element element) {
        final var marked = hasAny(element, annotations.getMarkedFqns());
        final var unmarked = hasAny(element, annotations.getUnmarkedFqns());
        if (marked == unmarked) {
            return Optional.empty();
        }
        return Optional.of(marked ? NON_NULL : unspecified);
    }

    @VisibleForTesting
    boolean hasAny(final AnnotatedConstruct construct, final Set<String> fqns) {
        for (final var mirror : construct.getAnnotationMirrors()) {
            final var fqn = annotationFqn(mirror);
            if (fqn != null && fqns.contains(fqn)) {
                return true;
            }
        }
        return false;
    }

    @VisibleForTesting
    @Nullable
    String annotationFqn(final AnnotationMirror mirror) {
        final var annotationType = mirror.getAnnotationType();
        final var annotationElement = annotationType.asElement();
        if (annotationElement instanceof TypeElement) {
            return ((TypeElement) annotationElement).getQualifiedName().toString();
        }
        return null;
    }
}
