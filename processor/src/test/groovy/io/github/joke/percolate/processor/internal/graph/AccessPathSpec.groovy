package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class AccessPathSpec extends Specification {

    @Subject
    AccessPath path = new AccessPath(['address', 'street'])

    def 'of wraps a single segment as the whole path'() {
        when:
        def single = AccessPath.of('street')

        then:
        0 * _

        expect:
        single.segments == ['street']
    }

    def 'splitDotted yields no segments for a null or empty path'() {
        when:
        def fromNull = path.splitDotted(null)
        def fromEmpty = path.splitDotted('')

        then:
        0 * _

        expect:
        fromNull.empty
        fromEmpty.empty
    }

    def 'splitDotted splits on every dot and keeps a trailing empty segment'() {
        when:
        def segments = path.splitDotted('address.street.')

        then:
        0 * _

        expect:
        segments == ['address', 'street', '']
    }

    def 'lastSegment is the final segment, or empty for an empty path'() {
        when:
        def last = path.lastSegment()
        def emptyLast = new AccessPath([]).lastSegment()

        then:
        0 * _

        expect:
        last == 'street'
        emptyLast == ''
    }

    def 'toString joins the segments with dots'() {
        when:
        def text = path.toString()

        then:
        0 * _

        expect:
        text == 'address.street'
    }
}
