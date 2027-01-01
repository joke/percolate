package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.WildcardType

/** {@link Wildcards}: what code writes in place of a wildcard. */
@Tag('unit')
class WildcardsSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror targetMirror = Mock(name: 'target')
    TypeMirror keyMirror = Mock(name: 'key')
    TypeMirror valueMirror = Mock(name: 'value')
    TypeMirror objectMirror = Mock(name: 'object')

    @Subject
    Wildcards wildcards = new Wildcards()

    def key = TypeUse.nonNull(keyMirror)
    def value = TypeUse.nullable(valueMirror)
    def targetType = TypeUse.nonNull(targetMirror, key, value)

    def 'a type without a wildcard is written as it is'() {
        Wildcards subject = Spy()

        when:
        def written = subject.writable(targetType, ctx)

        then:
        1 * subject.isWildcard(targetType.arguments[0], ctx) >> false
        1 * subject.isWildcard(targetType.arguments[1], ctx) >> false
        1 * subject._
        0 * _

        expect:
        written.is(targetType)
    }

    def 'a type with a wildcard is written with the bounds'() {
        Wildcards subject = Spy()
        def declared = TypeUse.nonNull(Mock(TypeMirror, name: 'declared'))

        when:
        def written = subject.writable(targetType, ctx)

        then:
        1 * subject.isWildcard(targetType.arguments[0], ctx) >> true
        1 * subject.targetContent(targetType.arguments[0], ctx) >> key
        1 * subject.targetContent(targetType.arguments[1], ctx) >> value
        1 * ctx.withArguments(targetType, key, value) >> declared
        1 * subject._
        0 * _

        expect:
        written.is(declared)
    }

    def 'a wildcard is known by its kind: #kind'() {
        when:
        def found = wildcards.isWildcard(key, ctx)

        then:
        1 * ctx.kind(TypeUse.nonNull(keyMirror)) >> kind
        0 * _

        expect:
        found == expected

        where:
        kind              | expected
        TypeKind.WILDCARD | true
        TypeKind.DECLARED | false
    }

    def 'a part that is no wildcard is read and written as it is'() {
        when:
        def read = wildcards.sourceContent(key, ctx)
        def written = wildcards.targetContent(key, ctx)

        then:
        2 * ctx.kind(TypeUse.nonNull(keyMirror)) >> TypeKind.DECLARED
        0 * _

        expect:
        read.is(key)
        written.is(key)
    }

    def 'an upper bound is what a wildcard of the source gives'() {
        WildcardType wildcard = Mock()
        def use = TypeUse.nonNull(wildcard, key)

        when:
        def read = wildcards.sourceContent(use, ctx)

        then:
        1 * ctx.kind { it.is(use) } >> TypeKind.WILDCARD
        1 * wildcard.extendsBound >> keyMirror
        0 * _

        expect:
        read.is(key)
    }

    def 'a wildcard of the source without an upper bound gives an Object'() {
        WildcardType wildcard = Mock()
        def use = TypeUse.nullable(wildcard, key)

        when:
        def read = wildcards.sourceContent(use, ctx)

        then:
        1 * ctx.kind { it.is(use) } >> TypeKind.WILDCARD
        1 * wildcard.extendsBound >> null
        1 * ctx.typeNamed('java.lang.Object') >> Optional.of(TypeUse.nonNull(objectMirror))
        0 * _

        expect:
        read == TypeUse.nullable(objectMirror)
    }

    def 'a wildcard of the target takes its bound, or else an Object'() {
        WildcardType wildcard = Mock()

        when:
        def bounded = wildcards.targetContent(TypeUse.nonNull(wildcard, key), ctx)
        def unbounded = wildcards.targetContent(TypeUse.nonNull(wildcard), ctx)

        then:
        1 * ctx.kind { TypeUse use ->
            verifyAll(use) {
                type.is(wildcard)
                arguments == [key]
            }
        } >> TypeKind.WILDCARD
        1 * ctx.kind { TypeUse use ->
            verifyAll(use) {
                type.is(wildcard)
                !arguments
            }
        } >> TypeKind.WILDCARD
        1 * ctx.typeNamed('java.lang.Object') >> Optional.of(TypeUse.nonNull(objectMirror))
        0 * _

        expect:
        bounded.is(key)
        unbounded == TypeUse.nonNull(objectMirror)
    }
}
