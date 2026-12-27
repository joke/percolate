package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.lib.javapoet.ParameterizedTypeName
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** {@link ArrayContainer}: the sequence of an array. */
@Tag('unit')
class ArrayContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
    TypeMirror element = Mock()

    @Subject
    ArrayContainer array = new ArrayContainer()

    def 'it matches an array only: #matches'() {
        when:
        def result = array.matches(type, ctx)

        then:
        1 * ctx.isArray(type) >> matches
        0 * _

        expect:
        result == matches

        where:
        matches << [true, false]
    }

    def 'it has no declaration'() {
        when:
        def result = array.erasure(ctx)

        then:
        0 * _

        expect:
        result.empty
    }

    def 'it opens a stream of its elements and copies by a clone'() {
        expect:
        array.intermediate() == 'java.util.stream.Stream'
        CodeBlock.of('$L\n', array.open(CodeBlock.of('x'))).toString() == 'java.util.Arrays.stream(x)\n'
        CodeBlock.of('$L\n', array.copy(CodeBlock.of('x'), of(TypeUse.nonNull(element)), ctx).get()).toString() == 'x.clone()\n'
    }

    def 'it makes an array of the component from a stream'() {
        def target = TypeUse.nonNull(type, TypeUse.nonNull(element))

        when:
        def closed = array.close('java.util.stream.Stream', CodeBlock.of('s'), target, ctx)

        then:
        1 * ctx.isArray(element) >> false
        1 * ctx.erasure(element) >> element
        2 * element.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        CodeBlock.of('$L\n', closed.get()).toString() == 's.toArray(p.T[]::new)\n'
    }

    def 'it cannot be made from another intermediate'() {
        when:
        def closed = array.close('reactor.core.publisher.Flux', CodeBlock.of('s'), TypeUse.nonNull(type), ctx)

        then:
        0 * _

        expect:
        closed.empty
    }

    def 'one value becomes an array'() {
        when:
        def code = array.wrap(CodeBlock.of('x'), of(TypeUse.nonNull(element)), ctx)

        then:
        1 * ctx.isArray(element) >> false
        1 * ctx.erasure(element) >> element
        2 * element.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        code.toString() == 'new p.T[] {x}'
    }

    def 'an array of a generic type is made with wildcards and cast'() {
        TypeMirror erased = Mock()
        TypeMirror argument = Mock()

        when:
        def code = array.wrap(CodeBlock.of('x'), of(TypeUse.nonNull(element, TypeUse.nonNull(argument))), ctx)

        then:
        1 * ctx.isArray(element) >> false
        1 * ctx.erasure(element) >> erased
        1 * erased.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        1 * element.accept({ it instanceof TypeVisitor }, null) >>
                ParameterizedTypeName.get(ClassName.get('p', 'T'), ClassName.get('p', 'A'))
        0 * _

        expect:
        code.toString() == '(p.T<p.A>[]) new p.T<?>[] {x}'
    }

    def 'the component of a nested array is made in the same way'() {
        TypeMirror nested = Mock()

        when:
        def name = array.creatable(TypeUse.nonNull(nested, TypeUse.nonNull(element)), ctx)

        then:
        1 * ctx.isArray(nested) >> true
        1 * ctx.isArray(element) >> false
        1 * ctx.erasure(element) >> element
        1 * element.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        name.toString() == 'p.T[]'
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
