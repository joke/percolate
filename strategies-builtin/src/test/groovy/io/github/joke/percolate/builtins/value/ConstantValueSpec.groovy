package io.github.joke.percolate.builtins.value

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.TextForm
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link ConstantValue} asks the forms of the target type for the literal of the text.
 */
@Tag('unit')
class ConstantValueSpec extends Specification {

    ResolveCtx ctx = Mock()
    TextForm form = Mock()
    ConstantValue constantValue = new ConstantValue()
    TypeMirror type = Mock()

    def 'the literal of the form gives a rule without premises that uses the option'() {
        when:
        def offers = Steps.of(constantValue.conversions(Goals.withConstant(type, '42', Nullability.NULLABLE), ctx))

        then:
        1 * ctx.textForm(TypeUse.nullable(type)) >> Optional.of(form)
        1 * form.literal('42', TypeUse.nullable(type), ctx) >> Optional.of(CodeBlock.of('42L'))
        0 * _

        expect:
        offers.size() == 1
        offers[0].premises.empty
        offers[0].kind == Rule.Kind.CONVERT
        offers[0].weight == Weights.STEP
        offers[0].label == '42L'
        offers[0].codegen.render(null).toString() == '42L'
        offers[0].consumed*.key == ['constant']
    }

    def 'a text that is no literal is refused, with the text and the target'() {
        def input = DirectiveInput.scalar('constant', 'abc', Subjects.none())

        when:
        def answer = constantValue.answerFor(form, input, 'abc', TypeUse.nonNull(type), ctx)

        then:
        1 * form.literal('abc', TypeUse.nonNull(type), ctx) >> Optional.empty()
        1 * ctx.simpleName(TypeUse.nonNull(type)) >> 'int'
        0 * _

        expect:
        answer instanceof Refusal
        answer.subject.is(Subjects.none())
        answer.reason.apply(null) == Optional.of("cannot coerce 'abc' to int")
    }

    def 'a type without a form is refused'() {
        when:
        def offers = Steps.of(constantValue.conversions(Goals.withConstant(type, 'abc'), ctx))

        then:
        1 * ctx.textForm(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.simpleName(TypeUse.nonNull(type)) >> 'Date'
        0 * _

        expect:
        offers*.class == [Refusal]
        offers[0].reason.apply(null) == Optional.of("cannot coerce 'abc' to Date")
    }

    def 'emits nothing (silence, not refusal) without a constant declared'() {
        when:
        def offers = Steps.of(constantValue.conversions(Goals.forTarget(type), ctx))

        then:
        0 * _

        expect:
        offers.empty
    }
}
