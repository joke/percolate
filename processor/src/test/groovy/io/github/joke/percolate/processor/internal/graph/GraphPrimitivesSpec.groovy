package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

/**
 * The small value types of the graph package: the empty-path edge cases of {@link TargetPath} / {@link AccessPath}.
 * Pure functions — no javac substrate, so no isolation.
 */
@Tag('unit')
class GraphPrimitivesSpec extends Specification {

    def 'TargetPath.of maps a null or empty segment to the empty path and a segment to a single-element path'() {
        when:
        def fromNull = TargetPath.of(null).segments
        def fromEmpty = TargetPath.of('').segments
        def fromName = TargetPath.of('name').segments

        then:
        0 * _

        expect:
        fromNull.empty
        fromEmpty.empty
        fromName == ['name']
    }

    def 'an empty TargetPath has an empty last segment; a populated one returns its tail'() {
        when:
        def empty = new TargetPath([]).lastSegment()
        def populated = TargetPath.of('name').lastSegment()

        then:
        0 * _

        expect:
        empty == ''
        populated == 'name'
    }

    def 'an empty AccessPath has an empty last segment; a populated one returns its tail'() {
        when:
        def empty = new AccessPath([]).lastSegment()
        def populated = AccessPath.of('street').lastSegment()

        then:
        0 * _

        expect:
        empty == ''
        populated == 'street'
    }
}
