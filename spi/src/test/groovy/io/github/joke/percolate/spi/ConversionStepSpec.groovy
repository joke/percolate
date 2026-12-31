package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.function.Consumer
import java.util.function.Function

/** A step of a conversion is a rule of the kind {@code CONVERT} with at most one input, which is non-null. */
@Tag('unit')
class ConversionStepSpec extends Specification {

    TypeMirror type = Mock()
    Codegen code = Mock()

    Rule rule(final ConversionStep step) {
        def rules = []
        step.match({ rules.add(it) } as Consumer, { rules.add(it) } as Consumer, { rules.add(it) } as Consumer)
        rules.first()
    }

    def 'a step from a type needs a non-null value of it'() {
        when:
        def made = rule(ConversionStep.from(type, 'convert', code))

        then:
        0 * _

        expect:
        made == Rule.of(Rule.Kind.CONVERT, 'convert', Weights.STEP, code, Premise.from(TypeUse.nonNull(type)))
    }

    def 'a step from a nullable type use needs a non-null value of it'() {
        when:
        def made = rule(ConversionStep.from(TypeUse.nullable(type), 'convert', code))

        then:
        0 * _

        expect:
        made == Rule.of(Rule.Kind.CONVERT, 'convert', Weights.STEP, code, Premise.from(TypeUse.nonNull(type)))
    }

    def 'a step of the source takes it as it is, as a present value'() {
        def source = TypeUse.nullable(type)

        when:
        def expression = rule(ConversionStep.ofSource(source, 'text', code))

        then:
        0 * _

        expect:
        expression == Rule.of(Rule.Kind.CONVERT, 'text', Weights.STEP, code, Premise.source(TypeUse.nonNull(type)))
    }

    def 'a constant has no input'() {
        when:
        def made = rule(ConversionStep.constant('"x"', code))

        then:
        0 * _

        expect:
        made == Rule.of(Rule.Kind.CONVERT, '"x"', Weights.STEP, code)
    }

    def 'each other fact of a step has its method'() {
        DirectiveInput option = Mock()
        def member = MemberRequest.field(io.github.joke.percolate.lib.javapoet.ClassName.get(String),
                io.github.joke.percolate.lib.javapoet.CodeBlock.of('""'), 'key')
        Function<Place, String> warning = Mock()
        def step = ConversionStep.constant('"x"', code)

        when:
        def made = rule(step.weighing(7).asPartial(true).consuming([option] as Set).requesting([member]).warning(warning))

        then:
        0 * _

        expect:
        verifyAll(made) {
            weight == 7
            partial
            consumed == [option] as Set
            memberRequests == [member]
            warnings == [warning]
        }
        !rule(step).partial
    }

    def 'two steps with the same facts are equal'() {
        expect:
        ConversionStep.constant('"x"', code) == ConversionStep.constant('"x"', code)
        ConversionStep.constant('"x"', code).hashCode() == ConversionStep.constant('"x"', code).hashCode()
        ConversionStep.constant('"x"', code) != ConversionStep.constant('"y"', code)
        ConversionStep.constant('"x"', code).toString().startsWith('ConversionStep(')
    }
}
