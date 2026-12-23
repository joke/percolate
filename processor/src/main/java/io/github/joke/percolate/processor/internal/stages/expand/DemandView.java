package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.MethodScope;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.DeclaredSource;
import io.github.joke.percolate.spi.Directive;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.ProduceDemand;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;

// The myopic ProduceDemand the driver hands a producer strategy for one unsatisfied Value (design D9). It
// exposes only local decision context — the demanded type and nullness, the in-effect @Map Directive, the
// declared-children goal set, the words for the declared target, and the nullness oracle — and no graph
// or engine handle. It carries no candidate snapshot: the engine sources every input port (design D1).
@RequiredArgsConstructor
// each field backs the ProduceDemand accessor of the same name; this is a deliberate myopic data-carrier adapter
@SuppressWarnings({"PMD.AvoidFieldNameMatchingMethodName"})
final class DemandView implements ProduceDemand {

    private final TypeMirror targetType;
    private final Nullability targetNullness;
    private final Optional<DeclaredSource> source;
    private final Optional<Directive> directive;
    private final Set<String> declaredChildren;
    private final Optional<String> declaredTarget;
    private final NullabilityResolver resolver;
    private final Scope demandScope;

    @Override
    public TypeMirror targetType() {
        return targetType;
    }

    @Override
    public Nullability targetNullness() {
        return targetNullness;
    }

    @Override
    public Optional<DeclaredSource> source() {
        return source;
    }

    @Override
    public Optional<Directive> directive() {
        return directive;
    }

    @Override
    public Set<String> declaredChildren() {
        return declaredChildren;
    }

    @Override
    public Optional<String> declaredTarget() {
        return declaredTarget;
    }

    @Override
    public Nullability nullnessOf(final TypeMirror type, final Element scope) {
        return resolver.resolve(type, scope);
    }

    @Override
    public Nullability elementNullness(final TypeMirror elementType) {
        return resolver.resolve(elementType, declaringType(demandScope));
    }

    // The type that declares the mapper method of scope; an element scope belongs to its nearest method scope.
    @VisibleForTesting
    Element declaringType(final Scope scope) {
        if (scope instanceof MethodScope) {
            return requireNonNull(((MethodScope) scope).getMethod().getMethod().getEnclosingElement());
        }
        return declaringType(scope.parent().orElseThrow());
    }
}
