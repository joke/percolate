package io.github.joke.percolate.spi.directive

import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

/** The three statements about what an input becomes in a reverse. */
@Tag('unit')
class ReversalSpec extends Specification {

    def 'a replacement has its own slot'() {
        def input = DirectiveInput.scalar('k', 'v', Subjects.none()).withSlot('A')

        expect:
        verifyAll(Reversal.replacedBy(input)) {
            replacement.get().is(input)
            !refusal.present
            slot == 'A'
        }
    }

    def 'a dropped input has no replacement and no reason'() {
        expect:
        verifyAll(Reversal.dropped()) {
            !replacement.present
            !refusal.present
            slot == ''
        }
    }

    def 'a refusal has its reason and the slot that an own input takes'() {
        expect:
        verifyAll(Reversal.refused('A', 'lost')) {
            !replacement.present
            refusal.get() == 'lost'
            slot == 'A'
        }
    }

    def 'two statements with the same content are equal'() {
        expect:
        Reversal.refused('A', 'lost') == Reversal.refused('A', 'lost')
        Reversal.refused('A', 'lost').hashCode() == Reversal.refused('A', 'lost').hashCode()
        Reversal.dropped() != Reversal.refused('', 'lost')
    }
}
