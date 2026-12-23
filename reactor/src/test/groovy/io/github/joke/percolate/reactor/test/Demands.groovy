package io.github.joke.percolate.reactor.test

import io.github.joke.percolate.spi.DeclaredSource
import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ProduceDemand

import javax.lang.model.element.Element
import javax.lang.model.type.TypeMirror

/**
 * Builds the myopic {@link ProduceDemand} the driver would hand a producer strategy, for unit specs that exercise a
 * single {@code reactor} strategy in isolation. Mirrors {@code strategies-builtin}'s test-only {@code Demands}
 * helper (not shared across modules, so re-declared here) narrowed to what the reactor strategies actually read:
 * the demanded target type, its source, its words and the nullness of its elements — none of them consult the directive,
 * the declared-children set or the nullness oracle.
 */
final class Demands {

    private Demands() {
    }

    /** A bare demand asking for {@code target}, {@code NON_NULL}, no directive, no declared children, no source. */
    static ProduceDemand forTarget(final TypeMirror target) {
        demand(target, null)
    }

    /** A bare demand asking for {@code target} that can use one source with the given type and nullness. */
    static ProduceDemand withSource(
            final TypeMirror target, final TypeMirror sourceType, final Nullability nullness, final String words = null) {
        demand(target, new DeclaredSource(sourceType, nullness), words)
    }

    /** A bare demand asking for a container with {@code @Nullable} elements. */
    static ProduceDemand withNullableElements(final TypeMirror target, final String words = null) {
        demand(target, null, words, Nullability.NULLABLE)
    }

    private static ProduceDemand demand(
            final TypeMirror target,
            final DeclaredSource source,
            final String words = null,
            final Nullability elements = Nullability.NON_NULL) {
        new ProduceDemand() {
            TypeMirror targetType() { target }

            Nullability targetNullness() { Nullability.NON_NULL }

            Optional<Directive> directive() { Optional.empty() }

            Optional<DeclaredSource> source() { Optional.ofNullable(source) }

            Set<String> declaredChildren() { [] as Set }

            Optional<String> declaredTarget() { Optional.ofNullable(words) }

            @SuppressWarnings('UnusedMethodParameter')
            Nullability nullnessOf(final TypeMirror type, final Element scope) { Nullability.NON_NULL }

            @SuppressWarnings('UnusedMethodParameter')
            Nullability elementNullness(final TypeMirror elementType) { elements }
        }
    }
}
