package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement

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
        refusal.call.empty
    }

    def 'a refusal can create its text for the place, and then has no subject'() {
        when:
        def refusal = Refusal.at({ Place at -> Optional.of(at.description()) })
        def text = refusal.text.apply(place)

        then:
        1 * place.description() >> 'the return value'
        0 * _

        expect:
        text == Optional.of('the return value')
        refusal.subject.is(Subjects.none())
        !refusal.fallback
        refusal.call.empty
    }

    def 'a refusal can be a fallback, and can name the call that it is about'() {
        MethodCandidate candidate = Mock()
        def refusal = Refusal.of(Subjects.none(), 'reason')

        when:
        def changed = refusal.asFallback(true).calling(candidate)

        then:
        0 * _

        expect:
        changed.fallback
        changed.call == Optional.of(candidate)
        changed.text.is(refusal.text)
        !changed.asFallback(false).fallback
        changed == changed.asFallback(true)
        changed.hashCode() == changed.asFallback(true).hashCode()
        changed != refusal
    }
}
