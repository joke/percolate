package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.ParameterizedTypeName
import io.github.joke.percolate.spi.container.Container
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.test.Rendering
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

    def 'it is the container of arrays'() {
        expect:
        array.typeName() == Container.ARRAY
    }

    def 'it opens a stream of its elements and copies by a clone'() {
        expect:
        array.intermediate() == 'java.util.stream.Stream'
        Rendering.text(array.open(), Rendering.of('x')) == 'java.util.Arrays.stream(x)'
        Rendering.text(array.copy(of(TypeUse.nonNull(element)), ctx).get(), Rendering.of('x')) == 'x.clone()'
    }

    def 'it makes an array of the component from a stream'() {
        def target = TypeUse.nonNull(type, TypeUse.nonNull(element))

        when:
        def closed = Rendering.text(array.close('java.util.stream.Stream', target, ctx).get(), Rendering.of('s'))

        then:
        1 * ctx.isArray { it.type.is(element) } >> false
        1 * ctx.erasure(TypeUse.nonNull(element)) >> TypeUse.nonNull(element)
        2 * element.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        closed == 's.toArray(p.T[]::new)'
    }

    def 'it cannot be made from another intermediate'() {
        when:
        def closed = array.close('reactor.core.publisher.Flux', TypeUse.nonNull(type), ctx)

        then:
        0 * _

        expect:
        closed.empty
    }

    def 'one value becomes an array'() {
        when:
        def code = array.wrap(of(TypeUse.nonNull(element)), ctx).render(Rendering.of('x'))

        then:
        1 * ctx.isArray { it.type.is(element) } >> false
        1 * ctx.erasure(TypeUse.nonNull(element)) >> TypeUse.nonNull(element)
        2 * element.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        code.toString() == 'new p.T[] {x}'
    }

    def 'an array of a generic type is made with wildcards and cast'() {
        TypeMirror erased = Mock()
        TypeMirror argument = Mock()

        when:
        def code = array.wrap(of(TypeUse.nonNull(element, TypeUse.nonNull(argument))), ctx).render(Rendering.of('x'))

        then:
        1 * ctx.isArray { it.type.is(element) } >> false
        1 * ctx.erasure { it.type.is(element) } >> TypeUse.nonNull(erased)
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
        1 * ctx.isArray { it.type.is(nested) } >> true
        1 * ctx.isArray { it.type.is(element) } >> false
        1 * ctx.erasure(TypeUse.nonNull(element)) >> TypeUse.nonNull(element)
        1 * element.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        name.toString() == 'p.T[]'
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
