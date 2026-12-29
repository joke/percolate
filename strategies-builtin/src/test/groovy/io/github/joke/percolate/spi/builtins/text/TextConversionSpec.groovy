package io.github.joke.percolate.spi.builtins.text

import io.github.joke.percolate.spi.builtins.test.Steps
import io.github.joke.percolate.Ambient
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Decline
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.TextForm
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The source of a goal to a text, and from a text. */
@Tag('unit')
class TextConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    TextForm form = Mock()
    TypeMirror string = Mock()
    TypeMirror other = Mock()
    TextConversion conversion = new TextConversion()

    def 'a goal without a source has no conversion'() {
        when:
        def answers = Steps.of(conversion.conversions(Goals.forTarget(string), ctx))

        then:
        0 * _

        expect:
        answers.empty
    }

    def 'nothing is offered if neither or both are a String: #both'() {
        def goal = Goals.demanding(TypeUse.nonNull(string), TypeUse.nonNull(other))

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> both
        1 * ctx.isType(other, 'java.lang.String') >> both
        0 * _

        expect:
        answers.empty

        where:
        both << [true, false]
    }

    def 'the answers are for the source as a present value'() {
        TextConversion subject = Spy()
        def goal = Goals.demanding(TypeUse.nonNull(string), TypeUse.nullable(other))

        when:
        def answers = subject.conversions(goal, ctx).toList()

        then:
        1 * subject.answers(TypeUse.nonNull(other), TypeUse.nonNull(string), ctx) >> Stream.empty()
        1 * subject._
        0 * _

        expect:
        answers.empty
    }

    def 'the source becomes a text with a total rule of the last resort'() {
        def source = TypeUse.nullable(other)
        def goal = Goals.demanding(TypeUse.nonNull(string), source)
        IncomingValues inputs = Mock()

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))
        def code = answers[0].codegen.render(inputs).toString()

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.callableMethods() >> null
        1 * ctx.textFormsOf(other) >> [form]
        1 * form.toText(CodeBlock.of(''), other, ctx) >> Optional.of(CodeBlock.of(''))
        1 * inputs.single() >> CodeBlock.of('value')
        1 * form.toText(CodeBlock.of('value'), other, ctx) >> Optional.of(CodeBlock.of('text'))
        _ * other.kind >> TypeKind.INT
        _ * string.kind >> TypeKind.INT
        0 * _

        expect:
        answers.size() == 1
        answers[0].kind == Rule.Kind.CONVERT
        answers[0].weight == Weights.LAST_RESORT
        !answers[0].partial
        answers[0].premises == [Premise.source(TypeUse.nonNull(other))]
        answers[0].label == Labels.conversion(other, string)
        code == 'text'
    }

    def 'a text becomes a value with a partial rule of the last resort'() {
        def source = TypeUse.nonNull(string)
        def goal = Goals.demanding(TypeUse.nonNull(other), source)
        IncomingValues inputs = Mock()

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))
        def code = answers[0].codegen.render(inputs).toString()

        then:
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.callableMethods() >> null
        1 * ctx.textFormsOf(other) >> [form]
        1 * form.fromText(CodeBlock.of(''), other, ctx) >> Optional.of(CodeBlock.of(''))
        1 * inputs.single() >> CodeBlock.of('value')
        1 * form.fromText(CodeBlock.of('value'), other, ctx) >> Optional.of(CodeBlock.of('parsed'))
        _ * other.kind >> TypeKind.INT
        _ * string.kind >> TypeKind.INT
        0 * _

        expect:
        answers[0].partial
        answers[0].weight == Weights.LAST_RESORT
        answers[0].premises == [Premise.source(source)]
        code == 'parsed'
    }

    def 'a form without the direction declines and names a method: to a text #toText'() {
        def goal = toText
                ? Goals.demanding(TypeUse.nonNull(string), TypeUse.nonNull(other))
                : Goals.demanding(TypeUse.nonNull(other), TypeUse.nonNull(string))

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.callableMethods() >> null
        1 * ctx.textFormsOf(other) >> [form]
        (toText ? 1 : 0) * form.toText(CodeBlock.of(''), other, ctx) >> Optional.empty()
        (toText ? 0 : 1) * form.fromText(CodeBlock.of(''), other, ctx) >> Optional.empty()
        _ * other.kind >> TypeKind.INT
        _ * string.kind >> TypeKind.INT
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Decline
        answers[0].route == 'a text conversion'
        answers[0].reason == "the text form cannot convert ${goal.source().get().text()} to ${goal.target().text()}".toString()
        answers[0].correction.get() ==
                "Add a method such as '${goal.target().text()} convert(${goal.source().get().text()} source)'".toString()

        where:
        toText << [true, false]
    }

    def 'a type without a text form is declined: to a text #toText'() {
        def goal = toText
                ? Goals.demanding(TypeUse.nonNull(string), TypeUse.nonNull(other))
                : Goals.demanding(TypeUse.nonNull(other), TypeUse.nonNull(string))

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.callableMethods() >> null
        1 * ctx.textFormsOf(other) >> []
        1 * ctx.simpleName(other) >> 'Locale'
        0 * _

        expect:
        answers == [Decline.of('a text conversion', "percolate ${direction} Locale".toString())]

        where:
        toText | direction
        true   | 'writes no text for'
        false  | 'reads no text as'
    }

    def 'two forms of the type are refused'() {
        TextForm second = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(string), TypeUse.nonNull(other))

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.callableMethods() >> null
        1 * ctx.textFormsOf(other) >> [form, second]
        1 * ctx.simpleName(other) >> 'Locale'
        0 * _

        expect:
        answers*.class == [Refusal]
        answers[0].subject == Subjects.none()
    }

    def 'a method of the author for the pair stops the conversion'() {
        CallableMethods methods = Mock()
        ExecutableElement element = Mock()
        VariableElement parameter = Mock()
        def method = new ResolvedMethod(element, string, [other], [])

        when:
        def answers = conversion.answers(TypeUse.nonNull(other), TypeUse.nonNull(string), ctx).toList()

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(string) >> Stream.of(new MethodCandidate(method, Mock(Receiver)))
        1 * ctx.isAssignable(string, string) >> true
        1 * element.parameters >> [parameter]
        1 * parameter.getAnnotation(Ambient) >> null
        1 * ctx.isAssignable(other, other) >> true
        0 * _

        expect:
        answers.empty
    }

    def 'two types that are no String give an empty stream'() {
        when:
        def answers = conversion.answers(TypeUse.nonNull(other), TypeUse.nonNull(other), ctx)

        then:
        2 * ctx.isType(other, 'java.lang.String') >> false
        0 * _

        expect:
        answers.toList().empty
    }
}
