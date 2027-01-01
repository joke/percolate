package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.conversion.Conversion
import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

/** A goal is asked of the conversions and of the strategies for rules. */
@Tag('unit')
class AnswersSpec extends Specification {

    Conversion conversion = Mock()
    RuleStrategy strategy = Mock()
    Goal goal = Mock()
    ResolveCtx ctx = Mock()
    Answers answers = new Answers([conversion], [strategy])

    def 'both roles are asked, and each answer comes with its extension'() {
        def refusal = Refusal.of(Subjects.none(), 'no')
        def decline = Decline.of('a route', 'no')

        when:
        def given = answers.of(goal, ctx).toList()

        then:
        1 * conversion.conversions(goal, ctx) >> Stream.of(refusal)
        1 * strategy.rules(goal, ctx) >> Stream.of(decline)
        0 * _

        expect:
        given*.answer == [refusal, decline]
        given*.extension == [conversion.getClass(), strategy.getClass()]
    }

    def 'an extension that asks for the form of a type with two gives only the refusal'() {
        def refusal = Refusal.of(Subjects.none(), 'two forms')
        def decline = Decline.of('a route', 'no')

        when:
        def given = answers.of(goal, ctx).toList()

        then:
        1 * conversion.conversions(goal, ctx) >> Stream.of(decline, decline).map { throw new TwoTextFormsException('two forms', refusal) }
        1 * strategy.rules(goal, ctx) >> { throw new TwoTextFormsException('two forms', refusal) }
        0 * _

        expect:
        given*.answer == [refusal, refusal]
        given*.extension == [conversion.getClass(), strategy.getClass()]
    }
}
