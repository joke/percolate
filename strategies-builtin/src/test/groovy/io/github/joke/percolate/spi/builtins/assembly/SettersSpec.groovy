package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException
import java.util.stream.Stream

/** The methods that put one property each into an object. */
@Tag('unit')
class SettersSpec extends Specification {

    ResolveCtx ctx = Mock()

    def 'the setters of a type are its set methods by their property, and the first one of a name counts'() {
        TypeElement type = Mock()
        ExecutableElement first = setter('setName')
        ExecutableElement second = setter('setName')
        ExecutableElement other = setter('configure')

        when:
        def found = Setters.of(type, ctx)

        then:
        1 * ctx.membersOf(type) >> Stream.of(first, second, other)
        1 * ctx.isMethod(first) >> true
        1 * ctx.isMethod(second) >> true
        1 * ctx.isMethod(other) >> true
        1 * ctx.isPrivate(first) >> false
        1 * ctx.isPrivate(second) >> false
        1 * ctx.isPrivate(other) >> false
        1 * ctx.isStatic(first) >> false
        1 * ctx.isStatic(second) >> false
        1 * ctx.isStatic(other) >> false
        0 * _

        expect:
        found == [name: first]
    }

    def 'a method with one parameter counts: method #method, private #hidden, static #shared, parameters #count'() {
        def parameters = (0..<count).collect { Mock(VariableElement) }
        def member = [getParameters: { parameters }] as ExecutableElement
        def answers = [isMethod: { found -> method }, isPrivate: { found -> hidden }, isStatic: { found -> shared }]
                as ResolveCtx

        expect:
        Setters.oneArgument(member, answers).toList().size() == result

        where:
        method   | hidden | shared | count | result
        true     | false  | false  | 1     | 1
        false    | false  | false  | 1     | 0
        true     | true   | false  | 1     | 0
        true     | false  | true   | 1     | 0
        true     | false  | false  | 2     | 0
    }

    def 'the property of #name with the prefix "#prefix" is #property'() {
        expect:
        Setters.property(name, prefix) == Optional.ofNullable(property)

        where:
        name       | prefix | property
        'name'     | ''     | 'name'
        'setName'  | 'set'  | 'name'
        'setURL'   | 'set'  | 'URL'
        'setX'     | 'set'  | 'x'
        'set'      | 'set'  | null
        'settle'   | 'set'  | null
        'getName'  | 'set'  | null
    }

    def 'a property is optional and has the type of the parameter'() {
        VariableElement parameter = Mock()
        TypeMirror type = Mock()
        def setter = [getParameters: { [parameter] }] as ExecutableElement

        when:
        def property = Setters.propertyOf('name', setter, ctx)

        then:
        1 * parameter.asType() >> type
        1 * ctx.typeUse(type, parameter) >> TypeUse.nonNull(type)
        0 * _

        expect:
        property == Property.optional('name', TypeUse.nonNull(type))
    }

    // No production code calls the constructor: the holder is a namespace.
    def 'the holder cannot be constructed'() {
        def constructor = Setters.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    private ExecutableElement setter(final String name) {
        def simpleName = [toString: { name }] as Name
        def parameters = [Mock(VariableElement)]
        [getSimpleName: { simpleName }, getParameters: { parameters }] as ExecutableElement
    }
}
