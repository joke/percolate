package io.github.joke.percolate.processor.internal.stages.expand

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * How deeply a type is nested.
 */
@Tag('unit')
class TypeDepthSpec extends Specification {

    def 'the depth of #use is #depth'() {
        expect:
        new TypeDepth().of(use) == depth

        where:
        use                                         || depth
        type('A')                                   || 1
        type('List', type('A'))                     || 2
        type('Map', type('A'), type('List', type('B'))) || 3
    }
}
