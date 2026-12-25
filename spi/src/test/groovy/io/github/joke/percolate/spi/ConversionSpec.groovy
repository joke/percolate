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
