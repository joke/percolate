package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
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

    def 'gives a rule without premises for a coercible long constant'() {
        when:
        def offers = constantValue.rules(Goals.withConstant(longType, '42', Nullability.NULLABLE), ctx).toList()

        then:
        1 * longType.kind >> TypeKind.LONG
        0 * _

        expect:
        offers.size() == 1
        def spec = offers[0]
        spec.premises.empty
        spec.codegen instanceof OperationCodegen
        spec.kind == Rule.Kind.CONVERT
        spec.weight == Weights.STEP
    }

    def 'coerces to a different primitive target'() {
        when:
        def offers = constantValue.rules(Goals.withConstant(intType, '7'), ctx).toList()

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        offers.size() == 1
        offers[0].premises.empty
    }

    def 'the label and rendered codegen are the exact coerced literal text'() {
        when:
        def offers = constantValue.rules(Goals.withConstant(intType, '7'), ctx).toList()
        def rendered = offers[0].codegen.render(null).toString()

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        offers[0].label == '7'
        rendered == '7'
    }

    def 'a coercible literal gives a rule without premises that uses the option'() {
        def input = DirectiveInput.scalar('constant', '7', Subjects.none())

        when:
        def answer = constantValue.answerFor(input, '7', intType, ctx)
        def rendered = answer.codegen.render(null).toString()

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        answer.label == '7'
        answer.weight == Weights.STEP
        answer.premises.empty
        answer.consumed == [input] as Set
        rendered == '7'
    }

    def 'an uncoercible literal is refused, with the literal and the target'() {
        Place place = Mock()

        when:
        def answer = constantValue.answerFor(
                DirectiveInput.scalar('constant', 'abc', Subjects.none()), 'abc', intType, ctx)
        def text = answer.text.apply(place)

        then:
        1 * intType.kind >> TypeKind.INT
        1 * ctx.simpleName(intType) >> 'int'
        0 * _

        expect:
        answer instanceof Refusal
        text == Optional.of("cannot coerce 'abc' to int")
    }

    def 'emits nothing (silence, not refusal) without a constant declared'() {
        when:
        def offers = constantValue.rules(Goals.forTarget(longType), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    def 'refuses an uncoercible constant, naming the offending literal and target'() {
        when:
        def offers = constantValue.rules(Goals.withConstant(intType, 'abc'), ctx).toList()

        then:
        1 * intType.kind >> TypeKind.INT
        1 * ctx.simpleName(intType) >> 'int'
        0 * _

        expect:
        offers.size() == 1
        def refusal = offers[0]
        refusal instanceof Refusal
        refusal.subject.is(Subjects.none())
        refusal.text.apply(null) == Optional.of("cannot coerce 'abc' to int")
    }
}
