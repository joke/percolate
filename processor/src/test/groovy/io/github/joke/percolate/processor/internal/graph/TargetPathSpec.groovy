package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.Port
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class TargetPathSpec extends Specification {

    def 'the argument of #segments is internal: declared #declared, last segment "#last"'() {
        def path = new TargetPath(segments)

        when:
        def actual = [path.argument, path.declared().segments, path.lastSegment()]

        then:
        0 * _

        expect:
        actual == [argument, declared, last]

        where:
        segments                    | argument | declared    | last
        []                          | false    | []          | ''
        ['a', 'b']                  | false    | ['a', 'b']  | 'b'
        [Port.ARGUMENT]             | true     | []          | ''
        ['a', Port.ARGUMENT]        | true     | ['a']       | 'a'
        ['a', Port.ARGUMENT, 'b']   | false    | ['a', 'b']  | 'b'
    }
}
