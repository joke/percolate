package io.github.joke.percolate.spi.builtins.test

import io.github.joke.percolate.spi.DeclaredSource
import io.github.joke.percolate.spi.DescendDemand
import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.Subjects

import javax.lang.model.element.Element
import javax.lang.model.type.TypeMirror

/**
 * Builds the myopic demand contexts the driver would hand a strategy, for unit specs that exercise a single strategy
 * in isolation. A {@link ProduceDemand} carries the demanded type and nullness, the in-effect {@code @Map}
 * {@link Directive}, the declared-children goal-spec set, the words for the declared target, and the nullness oracle; a
 * {@link DescendDemand} carries the concrete parent type, parent nullness, the single segment to resolve, and the
 * oracle. Neither exposes a candidate snapshot: the engine, not the strategy, sources every input port (design D1).
 */
final class Demands {

    private Demands() {
    }

    /**
     * A source-descent demand the driver hands an accessor strategy: the concrete parent type and the single member
     * segment to resolve. The {@code oracleNullness} is what the strategy's produced value is typed with.
     */
    static DescendDemand descend(final TypeMirror parent, final String seg,
                                 final Nullability oracleNullness = Nullability.NON_NULL) {
        new DescendDemand() {
            TypeMirror parentType() { parent }

            Nullability parentNullness() { Nullability.NON_NULL }

            String segment() { seg }

            Optional<Directive> directive() { Optional.empty() }

            @SuppressWarnings('UnusedMethodParameter')
            Nullability nullnessOf(final TypeMirror type, final Element scope) { oracleNullness }
        }
    }

    /** A bare demand asking for {@code target}, no directive. */
    static ProduceDemand forTarget(final TypeMirror target, final Nullability targetNullness = Nullability.NON_NULL) {
        demand(target, targetNullness, null, [] as Set, '', Nullability.NON_NULL)
    }

    /** A bare {@code NON_NULL} demand for {@code target} whose element nullness is {@code elementNullness}. */
    static ProduceDemand withElementNullness(final TypeMirror target, final Nullability elementNullness) {
        demand(target, Nullability.NON_NULL, null, [] as Set, '', Nullability.NON_NULL, elementNullness)
    }

    /** A demand for {@code target} that can use one source with the given type and nullness, and has the given element nullness. */
    static ProduceDemand withSource(
            final TypeMirror target,
            final Nullability targetNullness,
            final TypeMirror sourceType,
            final Nullability sourceNullness,
            final Nullability elementNullness = Nullability.NON_NULL) {
        demand(target, targetNullness, null, [] as Set, "the target 'slot'", Nullability.NON_NULL, elementNullness,
                new DeclaredSource(sourceType, sourceNullness))
    }

    /** An assembly demand asking for {@code target} whose declared-children goal spec is {@code declaredChildren}. */
    static ProduceDemand assembling(final TypeMirror target, final Set<String> declaredChildren) {
        demand(target, Nullability.NON_NULL, null, declaredChildren, '', Nullability.NON_NULL)
    }

    /** A demand asking for {@code target} whose directive declares a present {@code constant}. */
    static ProduceDemand withConstant(final TypeMirror target, final String constant) {
        demand(target, Nullability.NON_NULL, directive([scalar('constant', constant)]), [] as Set, '', Nullability.NON_NULL)
    }

    /**
     * A NON_NULL crossing demand for {@code target} naming {@code slot}, with an optional {@code defaultValue}
     * directive. Target-driven: the strategy reads only the demanded target/nullness, the directive, and the slot —
     * never a source candidate (the driver binds the reuse-only crossing ports).
     */
    static ProduceDemand crossing(
            final TypeMirror target,
            final String slot,
            final String defaultValue = null,
            final Nullability targetNullness = Nullability.NON_NULL) {
        demand(target, targetNullness, directive(defaultValue == null ? [] : [scalar('defaultValue', defaultValue)]),
                [] as Set, slot, Nullability.NON_NULL)
    }

    /** A demand asking for {@code target} whose directive declares a present {@code format}, optionally with {@code zone}. */
    static ProduceDemand withFormat(final TypeMirror target, final String format, final String zone = null) {
        def inputs = [scalar('format', format)] + (zone == null ? [] : [scalar('zone', zone)])
        demand(target, Nullability.NON_NULL, directive(inputs), [] as Set, '', Nullability.NON_NULL)
    }

    /** A demand asking for {@code target} whose directive declares a present {@code zone}, with no {@code format}. */
    static ProduceDemand withZone(final TypeMirror target, final String zone) {
        demand(target, Nullability.NON_NULL, directive([scalar('zone', zone)]), [] as Set, '', Nullability.NON_NULL)
    }

    /** A demand asking for {@code target} whose directive declares the given {@code @MapEnum} override table. */
    static ProduceDemand withEnumOverrides(final TypeMirror target, final List<DirectiveInput> enumOverrides) {
        demand(target, Nullability.NON_NULL, directive(enumOverrides), [] as Set, '', Nullability.NON_NULL)
    }

    /** A scalar {@link DirectiveInput} declared under {@code key}. */
    static DirectiveInput scalar(final String key, final String value) {
        DirectiveInput.scalar(key, value, Subjects.none())
    }

    private static ProduceDemand demand(final TypeMirror target, final Nullability targetNullness,
                                        final Directive directive, final Set<String> declaredChildren,
                                        final String targetWords, final Nullability oracleNullness,
                                        final Nullability elementNullness = Nullability.NON_NULL,
                                        final DeclaredSource source = null) {
        new ProduceDemand() {
            TypeMirror targetType() { target }

            Nullability targetNullness() { targetNullness }

            Optional<DeclaredSource> source() { Optional.ofNullable(source) }

            Optional<Directive> directive() { Optional.ofNullable(directive) }

            Set<String> declaredChildren() { declaredChildren }

            Optional<String> declaredTarget() { Optional.of(targetWords).filter { !it.empty } }

            @SuppressWarnings('UnusedMethodParameter')
            Nullability nullnessOf(final TypeMirror type, final Element scope) { oracleNullness }

            @SuppressWarnings('UnusedMethodParameter')
            Nullability elementNullness(final TypeMirror elementType) { elementNullness }
        }
    }

    private static Directive directive(final List<DirectiveInput> inputs, final List<String> sourcePath = []) {
        new Directive() {
            List<String> sourcePath() { sourcePath }

            List<DirectiveInput> inputs() { inputs }
        }
    }
}
