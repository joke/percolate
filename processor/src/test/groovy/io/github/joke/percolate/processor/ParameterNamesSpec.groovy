package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.processor.test.FakeElements.name

/**
 * When the names of the parameters are unknown.
 */
@Tag('unit')
class ParameterNamesSpec extends Specification {

    SourceTypes sources = new SourceTypes()

    @Subject
    ParameterNames names = new ParameterNames(sources)

    TypeElement owner = type('a.Out')

    TypeElement type(final String qualified) {
        TypeElement element = Stub()
        element.simpleName >> name(qualified.substring(qualified.lastIndexOf('.') + 1))
        element.qualifiedName >> name(qualified)
        element.enclosingElement >> null
        element
    }

    VariableElement parameter(final String parameter) {
        TypeMirror mirror = Stub()
        mirror.toString() >> 'int'
        VariableElement element = Stub()
        element.simpleName >> name(parameter)
        element.asType() >> mirror
        element
    }

    ExecutableElement executable(final ElementKind kind, final String... parameterNames) {
        def parameters = parameterNames.collect { parameter(it) }
        ExecutableElement element = Stub()
        element.kind >> kind
        element.simpleName >> name(kind == ElementKind.CONSTRUCTOR ? '<init>' : 'map')
        element.enclosingElement >> owner
        element.parameters >> parameters
        element
    }

    def 'the names of a compiled class are unknown only if all are numbered in order: #parameters'() {
        def method = executable(ElementKind.METHOD, parameters as String[])

        expect:
        names.areKnown(method) == known

        where:
        parameters       | known
        []               | true
        ['arg0', 'arg1'] | false
        ['arg0', 'name'] | true
        ['arg1', 'arg0'] | true
        ['first']        | true
    }

    def 'the names of a source are known'() {
        sources.add([owner] as Set)

        expect:
        names.areKnown(executable(ElementKind.METHOD, 'arg0'))
        names.unknown(executable(ElementKind.METHOD, 'arg0')).empty
    }

    def 'the error names the #member, its class and the argument of the compiler'() {
        expect:
        names.unknown(executable(kind, 'arg0', 'arg1')) == Optional.of('the class file of a.Out does not contain the ' +
                "parameter names of the ${member}(int,int). Compile a.Out with -parameters")

        where:
        kind                    | member
        ElementKind.CONSTRUCTOR | 'constructor Out'
        ElementKind.METHOD      | 'method map'
    }
}
