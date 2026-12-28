package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement

/**
 * The types that come from a source of the compilation.
 */
@Tag('unit')
class SourceTypesSpec extends Specification {

    def 'each root type of each round is kept by its name'() {
        TypeElement first = Mock()
        TypeElement second = Mock()
        Name one = Stub { toString() >> 'a.One' }
        Name two = Stub { toString() >> 'a.Two' }
        def types = new SourceTypes()

        when:
        types.add([first] as Set)
        types.add([second] as Set)

        then:
        1 * first.qualifiedName >> one
        1 * second.qualifiedName >> two
        0 * _

        expect:
        types.contains('a.One')
        !types.contains('a.Other')
        types.names() == ['a.One', 'a.Two'] as Set
    }
}
