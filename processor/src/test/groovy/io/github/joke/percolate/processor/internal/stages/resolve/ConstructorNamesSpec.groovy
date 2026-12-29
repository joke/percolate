package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The names of the constructor that creates a target.
 */
@Tag('unit')
class ConstructorNamesSpec extends Specification {

    ParameterNames names = Mock()
    ResolveCtx ctx = Mock()

    @Subject
    ConstructorNames constructors = new ConstructorNames(names)

    ExecutableElement executable(final ElementKind kind) {
        ExecutableElement element = Stub()
        element.kind >> kind
        element
    }

    Property declaredBy(final ExecutableElement executable) {
        VariableElement parameter = Stub()
        parameter.enclosingElement >> executable
        Property.required('arg0', type('String')).at(Subjects.of(parameter, null, null))
    }

    TypeElement typeIn(final ExecutableElement executable) {
        TypeElement type = Stub()
        type.enclosingElement >> executable
        type
    }

    def 'the constructor that declares a property is asked for its names'() {
        def constructor = executable(ElementKind.CONSTRUCTOR)
        TypeElement element = Stub()
        def target = type('T')
        def properties = [Property.optional('bare', type('String')), declaredBy(constructor)]

        when:
        def found = constructors.unknown(ctx, target, properties)

        then:
        1 * ctx.asTypeElement(target.type) >> Optional.of(element)
        1 * names.unknown(constructor) >> Optional.of('no names')
        0 * _

        expect:
        found == Optional.of('no names')
    }

    def 'a property of a method is none of a constructor'() {
        TypeElement element = Stub()
        def target = type('T')
        def properties = [declaredBy(executable(ElementKind.METHOD))]

        when:
        def found = constructors.unknown(ctx, target, properties)

        then:
        1 * ctx.asTypeElement(target.type) >> Optional.of(element)
        0 * _

        expect:
        found.empty
    }

    def 'a property without a declaration as a variable is none of a constructor'() {
        TypeElement element = Stub()
        def constructor = executable(ElementKind.CONSTRUCTOR)
        def target = type('T')
        def properties = [Property.required('a', type('String')).at(Subjects.of(typeIn(constructor), null, null))]

        when:
        def found = constructors.unknown(ctx, target, properties)

        then:
        1 * ctx.asTypeElement(target.type) >> Optional.of(element)
        0 * _

        expect:
        found.empty
    }
}
