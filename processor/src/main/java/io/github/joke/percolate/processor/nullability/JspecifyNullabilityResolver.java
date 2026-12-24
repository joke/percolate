package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.Nullability;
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
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static java.util.stream.Stream.concat;
import static java.util.stream.Stream.iterate;
import static javax.lang.model.type.TypeKind.TYPEVAR;
import static javax.lang.model.type.TypeKind.VOID;

// The one reader of nullness. The first rule with an answer decides (design D3 of change
// align-nullness-with-jspecify): a primitive type, the annotations of the declaration, the annotations of the type
// argument that replaces a type variable, the nearest mark, and then the default for unspecified nullness.
// Contradictory annotations at one place give no answer at this place. JSpecify makes no difference between
// @NullUnmarked and a missing mark, so both give the default.
@RequiredArgsConstructor
public final class JspecifyNullabilityResolver implements NullabilityResolver {

    private final NullabilityAnnotations annotations;
    private final Nullability unspecified;

    @Override
    public Nullability resolve(final TypeMirror type, final Element scope) {
        if (isNeverNull(type)) {
            return NON_NULL;
        }
        final var annotated = annotatedPlaces(type, scope).stream().map(this::annotatedNullness);
        final var marked = enclosing(scope).map(this::markedNullness);
        return concat(annotated, marked).flatMap(Optional::stream).findFirst().orElse(unspecified);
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
