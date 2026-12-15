package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.graph.Location.Role.ACCESS
import static io.github.joke.percolate.processor.internal.graph.Location.Role.LEAF

@Tag('unit')
class SourceLocationSpec extends Specification {

    @Subject
    SourceLocation nested = new SourceLocation(new AccessPath(['in', 'street']))

    def 'a single-segment source is a LEAF parameter root'() {
        when:
        def role = new SourceLocation(AccessPath.of('in')).role()

        then:
        0 * _

        expect:
        role == LEAF
    }

    def 'a multi-segment source is an ACCESS value'() {
        when:
        def role = nested.role()

        then:
        0 * _

        expect:
        role == ACCESS
    }

    def 'the segment encodes the access path and the slot is its last segment'() {
        when:
        def segment = nested.segment()
        def slot = nested.slotName()

        then:
        0 * _

        expect:
        segment == 'src[in.street]'
        slot == 'street'
    }
}
