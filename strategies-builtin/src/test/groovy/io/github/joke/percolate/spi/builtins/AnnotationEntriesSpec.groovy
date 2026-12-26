package io.github.joke.percolate.spi.builtins

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.AnnotationValue

/** The path that a written member of a mapping annotation declares. */
@Tag('unit')
class AnnotationEntriesSpec extends Specification {

    def 'the written path "#written" has the segments #segments'() {
        AnnotationValue value = Mock()

        when:
        def path = AnnotationEntries.pathOf([target: value], 'target')

        then:
        1 * value.value >> written
        0 * _

        expect:
        path == segments

        where:
        written                 | segments
        'address.street.number' | ['address', 'street', 'number']
        'name'                  | ['name']
        ''                      | []
        'a..b.'                 | ['a', '', 'b', '']
    }

    def 'a member that is not written gives the empty path'() {
        AnnotationValue value = Mock()

        when:
        def path = AnnotationEntries.pathOf([source: value], 'target')

        then:
        0 * _

        expect:
        path.empty
    }
}
