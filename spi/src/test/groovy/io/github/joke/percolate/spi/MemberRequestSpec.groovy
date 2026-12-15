package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.lib.javapoet.TypeName
import spock.lang.Specification
import spock.lang.Tag

/**
 * {@link MemberRequest} is the pseudo-sealed class-member request a strategy attaches to an {@link OperationSpec}
 * (design D2 of change {@code add-setter-assembly}): a {@link MemberRequest.Field} initialized once, or a
 * {@link MemberRequest.Method} carrying a statement body. Each leaf is a Lombok {@code @Value}, so equality is
 * structural, and both expose the dedup key the generate stage deduplicates by.
 */
@Tag('unit')
class MemberRequestSpec extends Specification {

    CodeBlock initializer = CodeBlock.of('$L', 0)
    CodeBlock body = CodeBlock.of('return null;')
    def parameter = new MemberRequest.Parameter(TypeName.INT, 'age')

    def 'field wraps the given type, initializer and dedup key in a Field'() {
        when:
        def request = MemberRequest.field(TypeName.INT, initializer, 'key')

        then:
        0 * _

        expect:
        request == new MemberRequest.Field(TypeName.INT, initializer, 'key')
    }

    def 'method wraps the given hint, return type, parameters, body and dedup key in a Method'() {
        when:
        def request = MemberRequest.method('assemblePerson', TypeName.INT, [parameter], body, 'key')

        then:
        0 * _

        expect:
        request == new MemberRequest.Method('assemblePerson', TypeName.INT, [parameter], body, 'key')
    }

    def 'a Field exposes its dedup key through the base type'() {
        when:
        MemberRequest request = MemberRequest.field(TypeName.INT, initializer, 'fmt-yyyy')

        then:
        0 * _

        expect:
        request.dedupKey == 'fmt-yyyy'
    }

    def 'a Method exposes its dedup key through the base type'() {
        when:
        MemberRequest request = MemberRequest.method('assemblePerson', TypeName.INT, [parameter], body, 'setter:Person:age')

        then:
        0 * _

        expect:
        request.dedupKey == 'setter:Person:age'
    }

    def 'a Method preserves parameter order'() {
        def name = new MemberRequest.Parameter(TypeName.get(String), 'name')

        when:
        def parameters = MemberRequest.method('assemblePerson', TypeName.INT, [name, parameter], body, 'key').parameters

        then:
        0 * _

        expect:
        parameters == [name, parameter]
    }

    def 'a Method copies its parameter list defensively'() {
        def parameters = [parameter]

        when:
        def request = MemberRequest.method('assemblePerson', TypeName.INT, parameters, body, 'key')
        parameters.clear()

        then:
        0 * _

        expect:
        request.parameters == [parameter]
    }

    def 'two Field instances over the same content are equal; over different content are not'() {
        when:
        def sameContent = MemberRequest.field(TypeName.INT, initializer, 'key') == MemberRequest.field(TypeName.INT, initializer, 'key')
        def differentType = MemberRequest.field(TypeName.INT, initializer, 'key') == MemberRequest.field(TypeName.LONG, initializer, 'key')
        def differentInitializer = MemberRequest.field(TypeName.INT, initializer, 'key') == MemberRequest.field(TypeName.INT, body, 'key')
        def differentKey = MemberRequest.field(TypeName.INT, initializer, 'key') == MemberRequest.field(TypeName.INT, initializer, 'other')

        then:
        0 * _

        expect:
        verifyAll {
            sameContent
            !differentType
            !differentInitializer
            !differentKey
        }
    }

    def 'two Method instances over the same content are equal; over different content are not'() {
        def other = new MemberRequest.Parameter(TypeName.LONG, 'id')

        when:
        def sameContent = MemberRequest.method('a', TypeName.INT, [parameter], body, 'key') ==
                MemberRequest.method('a', TypeName.INT, [parameter], body, 'key')
        def differentName = MemberRequest.method('a', TypeName.INT, [parameter], body, 'key') ==
                MemberRequest.method('b', TypeName.INT, [parameter], body, 'key')
        def differentReturnType = MemberRequest.method('a', TypeName.INT, [parameter], body, 'key') ==
                MemberRequest.method('a', TypeName.LONG, [parameter], body, 'key')
        def differentParameters = MemberRequest.method('a', TypeName.INT, [parameter], body, 'key') ==
                MemberRequest.method('a', TypeName.INT, [other], body, 'key')
        def differentBody = MemberRequest.method('a', TypeName.INT, [parameter], body, 'key') ==
                MemberRequest.method('a', TypeName.INT, [parameter], initializer, 'key')
        def differentKey = MemberRequest.method('a', TypeName.INT, [parameter], body, 'key') ==
                MemberRequest.method('a', TypeName.INT, [parameter], body, 'other')

        then:
        0 * _

        expect:
        verifyAll {
            sameContent
            !differentName
            !differentReturnType
            !differentParameters
            !differentBody
            !differentKey
        }
    }

    def 'a Method renders its content, and equal Methods share a hash code'() {
        when:
        def request = MemberRequest.method('assemblePerson', TypeName.INT, [parameter], body, 'key')
        def equal = MemberRequest.method('assemblePerson', TypeName.INT, [parameter], body, 'key')

        then:
        0 * _

        expect:
        request.toString().contains('assemblePerson')
        request.hashCode() == equal.hashCode()
    }

    def 'a Field renders its content, and equal Fields share a hash code'() {
        when:
        def request = MemberRequest.field(TypeName.INT, initializer, 'key')
        def equal = MemberRequest.field(TypeName.INT, initializer, 'key')

        then:
        0 * _

        expect:
        request.toString().contains('key')
        request.hashCode() == equal.hashCode()
    }

    def 'a Field never equals a Method'() {
        when:
        def equal = MemberRequest.field(TypeName.INT, initializer, 'key') ==
                MemberRequest.method('a', TypeName.INT, [], initializer, 'key')

        then:
        0 * _

        expect:
        !equal
    }

    def 'a Parameter exposes its type and name'() {
        when:
        def type = parameter.type
        def name = parameter.name

        then:
        0 * _

        expect:
        type == TypeName.INT
        name == 'age'
    }

    def 'two Parameter instances over the same type and name are equal; over different ones are not'() {
        when:
        def sameContent = new MemberRequest.Parameter(TypeName.INT, 'age') == new MemberRequest.Parameter(TypeName.INT, 'age')
        def differentType = new MemberRequest.Parameter(TypeName.INT, 'age') == new MemberRequest.Parameter(TypeName.LONG, 'age')
        def differentName = new MemberRequest.Parameter(TypeName.INT, 'age') == new MemberRequest.Parameter(TypeName.INT, 'id')

        then:
        0 * _

        expect:
        verifyAll {
            sameContent
            !differentType
            !differentName
        }
    }
}
