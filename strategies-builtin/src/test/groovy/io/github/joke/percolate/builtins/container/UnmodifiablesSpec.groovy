package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** {@link Unmodifiables}: the wrapper for a target that is marked as unmodifiable. */
@Tag('unit')
class UnmodifiablesSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
    TypeElement declaration = Mock()
    Name name = Mock()

    @Subject
    Unmodifiables unmodifiables = new Unmodifiables()

    def 'the wrapper of #declared is #expected'() {
        def target = TypeUse.nonNull(type).withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def wrapper = unmodifiables.wrapper(target, ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        1 * declaration.qualifiedName >> name
        1 * name.toString() >> declared
        0 * _

        expect:
        wrapper == Optional.ofNullable(expected)

        where:
        declared                  | expected
        'java.util.List'          | 'unmodifiableList'
        'java.util.Set'           | 'unmodifiableSet'
        'java.util.Collection'    | 'unmodifiableCollection'
        'java.util.Map'           | 'unmodifiableMap'
        'java.util.SequencedMap'  | 'unmodifiableSequencedMap'
        'java.util.SortedMap'     | 'unmodifiableSortedMap'
        'java.util.NavigableMap'  | 'unmodifiableNavigableMap'
        'java.util.ArrayList'     | null
        'java.lang.Object'        | null
    }

    def 'a target without a mark has no wrapper'() {
        when:
        def wrapped = unmodifiables.isWrapped(TypeUse.nonNull(type), ctx)

        then:
        0 * _

        expect:
        !wrapped
    }

    def 'the value is wrapped with the type arguments of the target'() {
        TypeMirror key = Mock()
        def target = TypeUse.nonNull(type, TypeUse.nonNull(key), TypeUse.nonNull(key))
                .withModifiability(Modifiability.VIEW)

        when:
        def code = unmodifiables.applied(target, CodeBlock.of('m'), ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        1 * declaration.qualifiedName >> name
        1 * name.toString() >> 'java.util.Map'
        2 * ctx.kind(TypeUse.nonNull(key)) >> TypeKind.DECLARED
        2 * key.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'K')
        0 * _

        expect:
        code.toString() == 'java.util.Collections.<p.K, p.K>unmodifiableMap(m)'
    }

    def 'a #wrapper with a #key key names its type arguments: #named'() {
        TypeMirror keyType = Mock()
        def target = TypeUse.nonNull(type, TypeUse.nonNull(keyType))

        when:
        def code = unmodifiables.wrapperArguments(wrapper, target, ctx)

        then:
        (sorted ? 1 : 0) * ctx.kind(TypeUse.nonNull(keyType)) >> key
        (named ? 1 : 0) * ctx.kind(TypeUse.nonNull(keyType)) >> key
        (named ? 1 : 0) * keyType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'K')
        0 * _

        expect:
        code.toString() == (named ? '<p.K>' : '')

        where:
        wrapper                    | key               | sorted | named
        'unmodifiableSortedMap'    | TypeKind.DECLARED | true   | true
        'unmodifiableSortedMap'    | TypeKind.WILDCARD | true   | false
        'unmodifiableNavigableMap' | TypeKind.WILDCARD | true   | false
    }

    def 'a raw sorted map has no type arguments'() {
        when:
        def code = unmodifiables.wrapperArguments('unmodifiableSortedMap', TypeUse.nonNull(type), ctx)

        then:
        0 * _

        expect:
        code.toString() == ''
    }

    def 'a raw target has no type arguments'() {
        when:
        def code = unmodifiables.typeArguments(TypeUse.nonNull(type), ctx)

        then:
        0 * _

        expect:
        code.toString() == ''
    }
}
