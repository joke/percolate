package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement

import static io.github.joke.percolate.processor.test.FakeElements.name

/**
 * The types that come from a source of the compilation.
 */
@Tag('unit')
class SourceTypesSpec extends Specification {

    def 'each root type of each round is kept by its name'() {
        TypeElement first = Mock()
        TypeElement second = Mock()
        Name one = name('a.One')
        Name two = name('a.Two')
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
