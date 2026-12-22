package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.Nullability;
import jakarta.inject.Inject;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.AnnotatedConstruct;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Nullability.UNKNOWN;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class JspecifyNullabilityResolver implements NullabilityResolver {

    private final NullabilityAnnotations annotations;
    private final Elements elements;

    @Override
    public Nullability resolve(final TypeMirror type, final Element scope) {
        // Neither type is enough for a member of a generic base type (design D4 of change resolve-generic-signatures):
        // `@Nullable T` annotates only the declared type, a `@Nullable` type argument only the resolved one.
        if (isNullablePosition(type, scope)) {
            return NULLABLE;
        }
        final var fromEnclosing = markedNullabilityOfEnclosing(scope);
        if (fromEnclosing != null) {
            return fromEnclosing;
        }
        final var fromPackage = markedNullabilityOfPackage(scope);
        return fromPackage != null ? fromPackage : UNKNOWN;
    }

    @VisibleForTesting
    boolean isNullablePosition(final TypeMirror type, final Element scope) {
        return isNullable(type) || declaredType(scope).filter(this::isNullable).isPresent();
    }

    @VisibleForTesting
    boolean isNullable(final TypeMirror type) {
        return hasAny(type, annotations.getNullableFqns());
    }

    // The type as written at scope: a method's return type, or a parameter's or field's own type.
    @VisibleForTesting
    Optional<TypeMirror> declaredType(final Element scope) {
        if (scope instanceof ExecutableElement) {
            return Optional.of(((ExecutableElement) scope).getReturnType());
        }
        return scope instanceof VariableElement ? Optional.of(scope.asType()) : Optional.empty();
    }

    @VisibleForTesting
    @Nullable
    Nullability markedNullabilityOfEnclosing(final Element scope) {
        for (var current = scope; current != null; current = current.getEnclosingElement()) {
            final var marked = markedNullability(current);
            if (marked != null) {
                return marked;
            }
        }
        return null;
    }

    @VisibleForTesting
    @Nullable
    Nullability markedNullabilityOfPackage(final Element scope) {
        final var pkg = elements.getPackageOf(scope);
        return pkg == null ? null : markedNullability(pkg);
    }

    @VisibleForTesting
    @Nullable
    Nullability markedNullability(final AnnotatedConstruct construct) {
        if (hasAny(construct, annotations.getUnmarkedFqns())) {
            return UNKNOWN;
        }
        return hasAny(construct, annotations.getMarkedFqns()) ? NON_NULL : null;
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
