package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import java.util.function.Consumer

/**
 * A {@link Refusal} states why a goal is not reached: with a fixed text, or with a text for the place of the goal.
 */
@Tag('unit')
class RefusalSpec extends Specification {

    Place place = Mock()

    def 'a refusal with a message has this text at each place, at its subject'() {
        def subject = Subjects.of(Mock(ExecutableElement), null, null)

        when:
        def refusal = Refusal.of(subject, 'not possible')
        def text = refusal.text.apply(place)

        then:
        0 * _

        expect:
        text == Optional.of('not possible')
        refusal.subject.is(subject)
        !refusal.fallback
    }

    def 'a refusal can create its text for the place, and then has no subject'() {
        when:
        def refusal = Refusal.at { Place at -> Optional.of(at.description()) }
        def text = refusal.text.apply(place)

        then:
        1 * place.description() >> 'the return value'
        0 * _

        expect:
        text == Optional.of('the return value')
        refusal.subject.is(Subjects.none())
        !refusal.fallback
    }

    def 'a refusal can be a fallback'() {
        def refusal = Refusal.of(Subjects.none(), 'reason')

        when:
        def changed = refusal.asFallback(true)

        then:
        0 * _

        expect:
        changed.fallback
        changed.text.is(refusal.text)
        !changed.asFallback(false).fallback
        changed != refusal
        changed.asFallback(false) == refusal
        changed.hashCode() == refusal.asFallback(true).hashCode()
    }

    def 'a refusal gives itself to the consumer of refusals'() {
        Consumer<Rule> rules = Mock()
        Consumer<Refusal> refusals = Mock()
        def refusal = Refusal.of(Subjects.none(), 'reason')

        when:
        refusal.match(rules, refusals)

        then:
        1 * refusals.accept(refusal)
        0 * _
    }
}
