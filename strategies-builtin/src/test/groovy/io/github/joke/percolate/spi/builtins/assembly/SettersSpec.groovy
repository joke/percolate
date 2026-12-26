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
        3 * ctx.isMethod(_ as ExecutableElement) >> true
        3 * ctx.isPrivate(_ as ExecutableElement) >> false
        3 * ctx.isStatic(_ as ExecutableElement) >> false
        0 * _

        expect:
        found == [name: first]
    }

    def 'a method with one parameter counts: method #method, private #hidden, static #shared, parameters #count'() {
        ExecutableElement member = Stub {
            getParameters() >> (0..<count).collect { Mock(VariableElement) }
        }
        ResolveCtx answers = Stub {
            isMethod(member) >> method
            isPrivate(member) >> hidden
            isStatic(member) >> shared
        }

        expect:
        Setters.oneArgument(member, answers).toList().size() == result

        where:
        method   | hidden | shared | count || result
        true     | false  | false  | 1     || 1
        false    | false  | false  | 1     || 0
        true     | true   | false  | 1     || 0
        true     | false  | true   | 1     || 0
        true     | false  | false  | 2     || 0
    }

    def 'the property of #name with the prefix "#prefix" is #property'() {
        expect:
        Setters.property(name, prefix) == Optional.ofNullable(property)

        where:
        name       | prefix || property
        'name'     | ''     || 'name'
        'setName'  | 'set'  || 'name'
        'setURL'   | 'set'  || 'URL'
        'setX'     | 'set'  || 'x'
        'set'      | 'set'  || null
        'settle'   | 'set'  || null
        'getName'  | 'set'  || null
    }

    def 'a property is optional and has the type of the parameter'() {
        VariableElement parameter = Mock()
        TypeMirror type = Mock()
        ExecutableElement setter = Stub { getParameters() >> [parameter] }

        when:
        def property = Setters.propertyOf('name', setter, ctx)

        then:
        1 * parameter.asType() >> type
        1 * ctx.typeUse(type, parameter) >> TypeUse.nonNull(type)
        0 * _

        expect:
        property == Property.optional('name', TypeUse.nonNull(type))
    }

    private ExecutableElement setter(final String name) {
        def simpleName = [toString: { name }] as Name
        Stub(ExecutableElement) {
            getSimpleName() >> simpleName
            getParameters() >> [Stub(VariableElement)]
        }
    }
}
