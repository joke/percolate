package io.github.joke.percolate.spi.builtins.test

import io.github.joke.percolate.spi.DescendDemand
import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.TypeUse

import javax.lang.model.type.TypeMirror

/**
 * Builds the myopic demand contexts the driver would hand a strategy, for unit specs that exercise a single strategy
 * in isolation. A {@link ProduceDemand} carries the demanded type use, the in-effect {@code @Map}
 * {@link Directive}, the declared-children goal-spec set and the words for the declared target; a
 * {@link DescendDemand} carries the parent and the single segment to resolve. Neither exposes a candidate snapshot:
 * the engine, not the strategy, sources every input port (design D1).
 */
final class Demands {

    private Demands() {
    }

    /** A source-descent demand the driver hands an accessor strategy: the parent and the single member segment to resolve. */
    static DescendDemand descend(final TypeMirror parentType, final String seg) {
        new DescendDemand() {
            TypeUse parent() { TypeUse.nonNull(parentType) }

            String segment() { seg }

            Optional<Directive> directive() { Optional.empty() }
        }
    }

    /** A bare demand asking for {@code target}, no directive. */
    static ProduceDemand forTarget(final TypeMirror target, final Nullability targetNullness = Nullability.NON_NULL) {
        demanding(new TypeUse(target, targetNullness, []))
    }

    /** A bare demand asking for {@code target} with its parts, no directive. */
    static ProduceDemand demanding(final TypeUse target, final TypeUse source = null) {
        demand(target, null, [] as Set, source == null ? '' : "the target 'slot'", source)
    }

    /** The demand for an element of a container: {@code target} from {@code source}. */
    static ProduceDemand element(final TypeUse target, final TypeUse source) {
        demand(target, null, [] as Set, 'an element', source, true)
    }

    /** An assembly demand asking for {@code target} whose declared-children goal spec is {@code declaredChildren}. */
    static ProduceDemand assembling(final TypeMirror target, final Set<String> declaredChildren,
                                    final Nullability targetNullness = Nullability.NON_NULL) {
        demand(new TypeUse(target, targetNullness, []), null, declaredChildren, '')
    }

    /** A demand asking for {@code target} whose directive declares a present {@code constant}. */
    static ProduceDemand withConstant(final TypeMirror target, final String constant,
                                      final Nullability targetNullness = Nullability.NON_NULL) {
        demand(new TypeUse(target, targetNullness, []), directive([scalar('constant', constant)]), [] as Set, '')
    }

    /**
     * A crossing demand for {@code target} naming {@code slot}, with an optional {@code defaultValue}
     * directive. Target-driven: the strategy reads only the demanded target, the directive, and the slot —
     * never a source candidate (the driver binds the reuse-only crossing ports).
     */
    static ProduceDemand crossing(
            final TypeMirror target,
            final String slot,
            final String defaultValue = null,
            final Nullability targetNullness = Nullability.NON_NULL) {
        demand(new TypeUse(target, targetNullness, []),
                directive(defaultValue == null ? [] : [scalar('defaultValue', defaultValue)]), [] as Set, slot)
    }

    /** A demand asking for {@code target} whose directive declares a present {@code format}, optionally with {@code zone}. */
    static ProduceDemand withFormat(final TypeMirror target, final String format, final String zone = null,
                                    final Nullability targetNullness = Nullability.NON_NULL) {
        def inputs = [scalar('format', format)] + (zone == null ? [] : [scalar('zone', zone)])
        demand(new TypeUse(target, targetNullness, []), directive(inputs), [] as Set, '')
    }

    /** A demand asking for {@code target} whose directive declares a present {@code zone}, with no {@code format}. */
    static ProduceDemand withZone(final TypeMirror target, final String zone) {
        demand(TypeUse.nonNull(target), directive([scalar('zone', zone)]), [] as Set, '')
    }

    /** A demand asking for {@code target} whose directive declares the given {@code @MapEnum} override table. */
    static ProduceDemand withEnumOverrides(final TypeMirror target, final List<DirectiveInput> enumOverrides) {
        demand(TypeUse.nonNull(target), directive(enumOverrides), [] as Set, '')
    }

    /** A scalar {@link DirectiveInput} declared under {@code key}. */
    static DirectiveInput scalar(final String key, final String value) {
        DirectiveInput.scalar(key, value, Subjects.none())
    }

    private static ProduceDemand demand(final TypeUse demanded, final Directive directive,
                                        final Set<String> declaredChildren, final String targetWords,
                                        final TypeUse source = null, final boolean element = false) {
        new ProduceDemand() {
            TypeUse target() { demanded }

            Optional<TypeUse> source() { Optional.ofNullable(source) }

            Optional<Directive> directive() { Optional.ofNullable(directive) }

            Set<String> declaredChildren() { declaredChildren }

            Optional<String> declaredTarget() { Optional.of(targetWords).filter { !it.empty } }

            boolean isElement() { element }
        }
    }

    private static Directive directive(final List<DirectiveInput> inputs, final List<String> sourcePath = []) {
        new Directive() {
            List<String> sourcePath() { sourcePath }

            List<DirectiveInput> inputs() { inputs }
        }
    }
}
