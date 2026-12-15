package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.graph.Location.Role.FREE

@Tag('unit')
class TargetLocationSpec extends Specification {

    @Subject
    TargetLocation nested = new TargetLocation(new TargetPath(['address', 'street']))

    def 'a target is a FREE value'() {
        when:
        def role = nested.role()

        then:
        0 * _

        expect:
        role == FREE
    }

    def 'the segment encodes the target path and the slot is its last segment'() {
        when:
        def segment = nested.segment()
        def slot = nested.slotName()

        then:
        0 * _

        expect:
        segment == 'tgt[address.street]'
        slot == 'street'
    }

    def 'only the empty target path is a return root'() {
        when:
        def root = new TargetLocation(new TargetPath([])).returnRoot
        def nestedRoot = nested.returnRoot

        then:
        0 * _

        expect:
        root
        !nestedRoot
    }
}
