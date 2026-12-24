package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link DirectAssign} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the strategy asks the seam only if percolate copies the target and
 * if the source is a subtype; the target {@link TypeMirror} is an opaque, never-interrogated token.
 */
@Tag('unit')
class DirectAssignSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()

    def 'emits a zero-cost identity operation that produces the demanded target'() {
        when:
        def specs = new DirectAssign().expand(Demands.forTarget(target), ctx)*.spec

        then:
        1 * ctx.isArray(target) >> false
        1 * ctx.asTypeElement(target) >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.weight == Weights.NOOP
        spec.childScope.empty
        spec.codegen instanceof OperationCodegen
        spec.ports.size() == 1
        spec.ports[0].name == 'value'
        spec.ports[0].use.type.is(target)
        spec.output.type.is(target)
        spec.output.nullness == Nullability.NON_NULL
    }

    def 'its single port is reuse-only: the driver binds an in-scope same-type source or the op does not apply'() {
        when:
        def specs = new DirectAssign().expand(Demands.forTarget(target), ctx)*.spec

        then:
        1 * ctx.isArray(target) >> false
        1 * ctx.asTypeElement(target) >> Optional.empty()
        0 * _

        expect: 'never minted — a same-type value already feeds the target directly (no self-copy manufacturing)'
        specs[0].ports[0].selector == Port.Selector.BY_TYPE && specs[0].ports[0].onMiss == Port.OnMiss.DECLINE
    }

    def 'is nullness-transparent: port and output carry the demanded nullness'() {
        when:
        def demand = Demands.forTarget(target, Nullability.NULLABLE)
        def specs = new DirectAssign().expand(demand, ctx)*.spec

        then:
        1 * ctx.isArray(target) >> false
        1 * ctx.asTypeElement(target) >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        specs[0].ports[0].use.nullness == Nullability.NULLABLE
        specs[0].output.nullness == Nullability.NULLABLE
    }

    def 'is labeled assign and renders the identity of its single input'() {
        when:
        def specs = new DirectAssign().expand(Demands.forTarget(target), ctx)*.spec

        then:
        1 * ctx.isArray(target) >> false
        1 * ctx.asTypeElement(target) >> Optional.empty()
        0 * _

        expect:
        specs[0].label == 'assign'
        specs[0].codegen.render(singleInput(io.github.joke.percolate.lib.javapoet.CodeBlock.of('$N', 'x'))).toString() == 'x'
    }

    def 'the use of a source as its supertype costs one step, so a method of the author wins'() {
        TypeMirror sourceType = Mock()

        when:
        def specs = new DirectAssign()
                .expand(Demands.demanding(TypeUse.nonNull(target), TypeUse.nonNull(sourceType)), ctx)*.spec

        then:
        1 * ctx.isArray(target) >> false
        1 * ctx.asTypeElement(target) >> Optional.empty()
        2 * ctx.isSameType(sourceType, target) >> false
        2 * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(target)) >> true
        2 * ctx.isArray(sourceType) >> false
        2 * ctx.isIterable(sourceType) >> false
        2 * ctx.isOptional(sourceType) >> false
        2 * ctx.isStream(sourceType) >> false
        2 * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> false
        0 * _

        expect:
        specs*.weight == [Weights.STEP]
    }

    def 'a container is not used as an Object, because the source itself never becomes the target'() {
        TypeMirror sourceType = Mock()

        when:
        def offers = new DirectAssign()
                .expand(Demands.demanding(TypeUse.nonNull(target), TypeUse.nonNull(sourceType)), ctx).toList()

        then:
        1 * ctx.isArray(target) >> false
        1 * ctx.asTypeElement(target) >> Optional.empty()
        1 * ctx.isSameType(sourceType, target) >> false
        1 * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(target)) >> true
        1 * ctx.isArray(sourceType) >> true
        0 * _

        expect:
        offers.empty
    }

    private static io.github.joke.percolate.spi.IncomingValues singleInput(final io.github.joke.percolate.lib.javapoet.CodeBlock value) {
        [single: { -> value }] as io.github.joke.percolate.spi.IncomingValues
    }
}
