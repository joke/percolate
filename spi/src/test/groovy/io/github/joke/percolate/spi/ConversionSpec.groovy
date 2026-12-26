package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * The {@link Conversion} base: the author supplies the input types and the code, the base makes one rule for each.
 */
@Tag('unit')
class ConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    Goal goal = Mock()
    TypeMirror inputType = Mock()
    TypeMirror otherType = Mock()
    TypeMirror targetType = Mock()
    OperationCodegen codegen = Mock()

    def 'each conversion is a rule from the non-null input'() {
        def subject = new TestConversion(steps: [
                new Conversion.Step(inputType, 'first', 3, codegen),
                new Conversion.Step(otherType, 'second', 4, codegen),
        ])

        when:
        def rules = subject.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> TypeUse.nullable(targetType)
        0 * _

        expect:
        rules*.label == ['first', 'second']
        rules*.weight == [3, 4]
        rules*.codegen == [codegen, codegen]
        rules*.premises == [[Premise.from(TypeUse.nonNull(inputType))], [Premise.from(TypeUse.nonNull(otherType))]]
        subject.asked.is(targetType)
    }

    def 'two steps with the same parts are equal, and a step that can throw is a different one'() {
        def step = new Conversion.Step(inputType, 'step', 1, codegen)

        expect:
        step == new Conversion.Step(inputType, 'step', 1, codegen, false)
        step.hashCode() == new Conversion.Step(inputType, 'step', 1, codegen).hashCode()
        step != new Conversion.Step(inputType, 'step', 1, codegen, true)
        step.toString().contains('partial=false')
    }

    def 'a step is total by default, and its rule is partial if the step says so'() {
        def total = new Conversion.Step(inputType, 'total', 1, codegen)
        def throwing = new Conversion.Step(otherType, 'throwing', 2, codegen, true)
        def subject = new TestConversion(steps: [total, throwing])

        when:
        def rules = subject.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> TypeUse.nonNull(targetType)
        0 * _

        expect:
        !total.partial
        rules*.partial == [false, true]
    }

    static class TestConversion extends Conversion {
        List<Conversion.Step> steps
        TypeMirror asked

        @Override
        protected Stream<Conversion.Step> conversions(final TypeMirror target, final ResolveCtx c) {
            asked = target
            steps.stream()
        }
    }
}
