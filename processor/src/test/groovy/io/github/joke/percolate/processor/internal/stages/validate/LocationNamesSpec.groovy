package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.SourceTypes
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.processor.test.FakeElements.name

/**
 * The words for a location.
 */
@Tag('unit')
class LocationNamesSpec extends Specification {

    SourceTypes sources = new SourceTypes()

    @Subject
    LocationNames names = new LocationNames(sources)

    TypeElement type(final String simple, final String qualified, final Element enclosing = null) {
        TypeElement element = Stub()
        element.simpleName >> name(simple)
        element.qualifiedName >> name(qualified)
        element.enclosingElement >> enclosing
        element
    }

    ExecutableElement method(final Element enclosing, final String simple, final String... parameterTypes) {
        def parameters = parameterTypes.collect { text -> parameter(text) }
        ExecutableElement element = Stub()
        element.simpleName >> name(simple)
        element.enclosingElement >> enclosing
        element.parameters >> parameters
        element
    }

    VariableElement field(final Element enclosing, final String simple) {
        VariableElement element = Stub()
        element.simpleName >> name(simple)
        element.enclosingElement >> enclosing
        element
    }

    VariableElement parameter(final String text) {
        TypeMirror mirror = Stub()
        mirror.toString() >> text
        VariableElement element = Stub()
        element.asType() >> mirror
        element
    }

    def 'a class is named by its qualified name, and a member by its class and its name'() {
        def owner = type('M', 'a.M')
        def field = field(owner, 'total')

        expect:
        names.name(owner) == 'a.M'
        names.name(field) == 'a.M#total'
        names.name(method(owner, 'map', 'a.A', 'int')) == 'a.M#map(a.A,int)'
        names.name(method(null, 'free')) == 'free()'
    }

    def 'an element is in a source if its outermost class is one: #known'() {
        def outer = type('M', 'a.M')
        def inner = type('In', 'a.M.In', outer)
        if (known) {
            sources.add([outer] as Set)
        }

        expect:
        names.isInSource(inner) == known
        names.isInSource(method(inner, 'map')) == known
        !names.isInSource(method(null, 'free'))

        where:
        known << [true, false]
    }

    def 'no subject names no location'() {
        Element mapper = Mock()

        when:
        def found = names.locate(Subjects.none(), mapper)

        then:
        0 * _

        expect:
        found.empty
    }

    def 'a subject is located at its element'() {
        def owner = type('M', 'a.M')
        def subject = Subjects.of(owner, null, null)

        expect:
        names.locate(subject, owner).get().name == 'a.M'
        !names.locate(subject, owner).get().inSource
    }
}
