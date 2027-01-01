package io.github.joke.percolate.builtins.text

import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.conversion.TextForm
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.Labels
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.code.Codegen
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The source of a goal to a text, and from a text. */
@Tag('unit')
class TextConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    TextForm form = Mock()
    TypeMirror stringType = Mock()
    TypeMirror otherType = Mock()
    TypeUse string = TypeUse.nonNull(stringType)
    TypeUse other = TypeUse.nonNull(otherType)
    TextConversion conversion = new TextConversion()

    def 'a goal without a source has no conversion'() {
        when:
        def answers = Steps.of(conversion.conversions(Goals.forTarget(stringType), ctx))

        then:
        0 * _

        expect:
        answers.empty
    }

    def 'nothing is offered if neither or both are a String: #both'() {
        def goal = Goals.demanding(string, other)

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
        def goal = Goals.demanding(string, TypeUse.nullable(otherType))

        when:
        def answers = subject.conversions(goal, ctx).toList()

        then:
        1 * subject.answers(other, string, ctx) >> Stream.empty()
        1 * subject._
        0 * _

        expect:
        answers.empty
    }

    def 'the source becomes a text with a total rule of the last resort'() {
        def source = TypeUse.nullable(otherType)
        def goal = Goals.demanding(string, source)
        Codegen written = Mock()

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.textForm(other) >> Optional.of(form)
        1 * form.toText(other, ctx) >> Optional.of(written)
        _ * otherType.kind >> TypeKind.INT
        _ * stringType.kind >> TypeKind.INT
        0 * _

        expect:
        answers.size() == 1
        answers[0].kind == Rule.Kind.CONVERT
        answers[0].weight == Weights.LAST_RESORT
        !answers[0].partial
        answers[0].premises == [Premise.source(other)]
        answers[0].label == Labels.conversion(other, string)
        answers[0].codegen.is(written)
    }

    def 'a text becomes a value with a partial rule of the last resort'() {
        def source = string
        def goal = Goals.demanding(other, source)
        Codegen parsed = Mock()

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.textForm(other) >> Optional.of(form)
        1 * form.fromText(other, ctx) >> Optional.of(parsed)
        _ * otherType.kind >> TypeKind.INT
        _ * stringType.kind >> TypeKind.INT
        0 * _

        expect:
        answers[0].partial
        answers[0].weight == Weights.LAST_RESORT
        answers[0].premises == [Premise.source(source)]
        answers[0].codegen.is(parsed)
    }

    def 'a form without the direction declines and names a method: to a text #toText'() {
        def goal = toText
                ? Goals.demanding(string, other)
                : Goals.demanding(other, string)

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.textForm(other) >> Optional.of(form)
        (toText ? 1 : 0) * form.toText(other, ctx) >> Optional.empty()
        (toText ? 0 : 1) * form.fromText(other, ctx) >> Optional.empty()
        _ * otherType.kind >> TypeKind.INT
        _ * stringType.kind >> TypeKind.INT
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
                ? Goals.demanding(string, other)
                : Goals.demanding(other, string)

        when:
        def answers = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.isType(other, 'java.lang.String') >> false
        1 * ctx.textForm(other) >> Optional.empty()
        1 * ctx.simpleName(other) >> 'Locale'
        0 * _

        expect:
        answers == [Decline.of('a text conversion', "percolate ${direction} Locale".toString())]

        where:
        toText | direction
        true   | 'writes no text for'
        false  | 'reads no text as'
    }

    def 'two types that are no String give an empty stream'() {
        when:
        def answers = conversion.answers(other, other, ctx)

        then:
        2 * ctx.isType(other, 'java.lang.String') >> false
        0 * _

        expect:
        answers.toList().empty
    }
}
