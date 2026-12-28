package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.SourceTypes
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

/**
 * The words for a location.
 */
@Tag('unit')
class LocationNamesSpec extends Specification {

    SourceTypes sources = new SourceTypes()

    @Subject
    LocationNames names = new LocationNames(sources)

    Name name(final String value) {
        Stub(Name) { toString() >> value }
    }

    TypeElement type(final String simple, final String qualified, final Element enclosing = null) {
        Stub(TypeElement) {
            getSimpleName() >> name(simple)
            getQualifiedName() >> name(qualified)
            getEnclosingElement() >> enclosing
        }
    }

    ExecutableElement method(final Element enclosing, final String simple, final String... parameterTypes) {
        def parameters = parameterTypes.collect { text ->
            TypeMirror mirror = Stub { toString() >> text }
            Stub(VariableElement) { asType() >> mirror }
        }
        Stub(ExecutableElement) {
            getSimpleName() >> name(simple)
            getEnclosingElement() >> enclosing
            getParameters() >> parameters
        }
    }

    def 'a class is named by its qualified name, and a member by its class and its name'() {
        def owner = type('M', 'a.M')
        VariableElement field = Stub {
            getSimpleName() >> name('total')
            getEnclosingElement() >> owner
        }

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
