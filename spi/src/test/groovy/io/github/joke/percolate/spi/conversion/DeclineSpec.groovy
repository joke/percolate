package io.github.joke.percolate.spi.conversion

import spock.lang.Specification
import spock.lang.Tag

import java.util.function.Consumer

/**
 * A {@link Decline} states why a strategy made no rule for a goal that it looked at.
 */
@Tag('unit')
class DeclineSpec extends Specification {

    def 'a decline has a route and a reason, and no correction'() {
        when:
        def decline = Decline.of('a number conversion', 'only numbers are converted')

        then:
        0 * _

        expect:
        verifyAll(decline) {
            route == 'a number conversion'
            reason == 'only numbers are converted'
            correction == Optional.empty()
        }
    }

    def 'a decline with a correction is another decline with the same route and reason'() {
        def decline = Decline.of('a method of the mapper', 'no method takes it')

        when:
        def corrected = decline.correcting('add one')

        then:
        0 * _

        expect:
        corrected == new Decline('a method of the mapper', 'no method takes it', Optional.of('add one'))
        corrected != decline
    }

    def 'a decline gives itself to the consumer of declines'() {
        Consumer<Rule> rules = Mock()
        Consumer<Refusal> refusals = Mock()
        Consumer<Decline> declines = Mock()
        def decline = Decline.of('a route', 'a reason')

        when:
        decline.match(rules, refusals, declines)

        then:
        1 * declines.accept(decline)
        0 * _
    }
}
