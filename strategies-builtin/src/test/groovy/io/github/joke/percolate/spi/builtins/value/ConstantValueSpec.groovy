package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link ConstantValue} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the strategy asks the seam no questions — it delegates coercion to
 * {@link io.github.joke.percolate.spi.LiteralCoercion} — so the mocked {@code ResolveCtx} stays unstubbed. The
 * target {@link TypeMirror} answers only {@code getKind()}, the raw JLS-model plumbing {@code LiteralCoercion}
 * itself reads (never a {@code ResolveCtx} seam question), and is otherwise never interrogated.
 */
@Tag('unit')
class ConstantValueSpec extends Specification {

    ResolveCtx ctx = Mock()
    ConstantValue constantValue = new ConstantValue()
    TypeMirror longType = Mock()
    TypeMirror intType = Mock()

    def 'emits a zero-port operation producing a NON_NULL value for a coercible long constant'() {
        when:
        def offers = constantValue.expand(Demands.withConstant(longType, '42', Nullability.NULLABLE), ctx).toList()

        then:
        1 * longType.kind >> TypeKind.LONG
        0 * _

        expect:
        offers.size() == 1
        def spec = offers[0].spec
        spec.ports.empty
        spec.childScope.empty
        spec.codegen instanceof OperationCodegen
        spec.output.type.is(longType)
        spec.output.nullness == Nullability.NON_NULL
        spec.weight == Weights.STEP
    }

    def 'coerces to a different primitive target'() {
        when:
        def offers = constantValue.expand(Demands.withConstant(intType, '7'), ctx).toList()

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        offers.size() == 1
        offers[0].spec.ports.empty
        offers[0].spec.output.type.is(intType)
    }

    def 'the label and rendered codegen are the exact coerced literal text'() {
        when:
        def offers = constantValue.expand(Demands.withConstant(intType, '7'), ctx).toList()
        def rendered = offers[0].spec.codegen.render(null).toString()

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        offers[0].spec.label == '7'
        rendered == '7'
    }

    def 'constantSpec wires a zero-port, STEP-weighted, NON_NULL spec whose label is the literal text'() {
        def literal = io.github.joke.percolate.lib.javapoet.CodeBlock.of('42L')
        def input = DirectiveInput.scalar('constant', '42', Subjects.none())

        when:
        def spec = constantValue.constantSpec(TypeUse.nonNull(longType), literal, input)
        def rendered = spec.codegen.render(null).toString()

        then:
        0 * _

        expect:
        spec.label == '42L'
        spec.ports.empty
        spec.output.type.is(longType)
        spec.output.nullness == Nullability.NON_NULL
        spec.weight == Weights.STEP
        rendered == '42L'

        and: 'the directive input it was built from is stamped consumed, so nothing else claims it'
        spec.consumed*.key == ['constant']
        spec.consumed*.value*.get() == ['42']
    }

    def 'offerFor carries a coercible literal into a constant spec'() {
        when:
        def offer = constantValue.offerFor(DirectiveInput.scalar('constant', '7', Subjects.none()), '7', TypeUse.nonNull(intType), ctx)

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        offer.spec.label == '7'
    }

    def 'offerFor refuses an uncoercible literal, naming it and the target'() {
        when:
        def offer = constantValue.offerFor(
                DirectiveInput.scalar('constant', 'abc', Subjects.none()), 'abc', TypeUse.nonNull(intType), ctx)

        then:
        1 * intType.kind >> TypeKind.INT
        1 * ctx.simpleName(intType) >> 'int'
        0 * _

        expect:
        offer instanceof Offer.Refusal
        offer.message == "cannot coerce 'abc' to int"
    }

    def 'emits nothing (silence, not refusal) without a constant declared'() {
        when:
        def offers = constantValue.expand(Demands.forTarget(longType), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    def 'refuses an uncoercible constant, naming the offending literal and target'() {
        when:
        def offers = constantValue.expand(Demands.withConstant(intType, 'abc'), ctx).toList()

        then:
        1 * intType.kind >> TypeKind.INT
        1 * ctx.simpleName(intType) >> 'int'
        0 * _

        expect:
        offers.size() == 1
        def refusal = offers[0]
        refusal instanceof Offer.Refusal
        refusal.subject.is(Subjects.none())
        refusal.message == "cannot coerce 'abc' to int"
    }
}
