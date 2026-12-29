package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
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

    TypeElement type(final String qualified, final Element enclosing) {
        TypeElement element = Stub()
        element.qualifiedName >> name(qualified)
        element.enclosingElement >> enclosing
        element
    }

    ExecutableElement method(final Element enclosing) {
        ExecutableElement element = Stub()
        element.enclosingElement >> enclosing
        element
    }

    def 'an element is declared by a source if its outermost class is one: #known'() {
        def outer = type('a.M', null)
        def inner = type('a.M.In', outer)
        def executable = method(inner)
        def free = method(null)
        def types = new SourceTypes()
        if (known) {
            types.add([outer] as Set)
        }

        expect:
        types.declares(outer) == known
        types.declares(inner) == known
        types.declares(executable) == known
        !types.declares(free)
        types.outermost(executable).get().is(outer)
        types.outermost(free).empty

        where:
        known << [true, false]
    }
}
