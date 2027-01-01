package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import javax.lang.model.element.Name
import io.github.joke.percolate.builtins.test.Rendering
import io.github.joke.percolate.spi.code.Codegen
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** {@link ListContainer}: the sequence List, with what it shares with Set. */
@Tag('unit')
class ListContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    @Subject
    ListContainer list = new ListContainer()

    def 'it is the container of java.util.List'() {
        expect:
        list.typeName() == 'java.util.List'
    }

    def 'it opens a stream of its elements'() {
        expect:
        list.intermediate() == 'java.util.stream.Stream'
        Rendering.text(list.open(), Rendering.of('x')) == 'x.stream()'
    }

    def 'it collects the elements of a stream only: #intermediate'() {
        def target = listOf(TypeUse.nonNull(type))

        when:
        def closed = list.close(intermediate, target, ctx).map { it.render(Rendering.of('s')) }

        then:
        asked * ctx.kind(TypeUse.nonNull(type)) >> TypeKind.DECLARED
        asked * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        closed.map { CodeBlock.of('$L\n', it).toString().replaceAll(/\n\s*/, '') } == expected

        where:
        intermediate                  | asked | expected
        'java.util.stream.Stream'     | 1     | Optional.of('s.<java.util.List<p.T>>collect(java.util.ArrayList::new, java.util.List::add, java.util.List::addAll)')
        'reactor.core.publisher.Flux' | 0     | Optional.empty()
    }

    def 'one value becomes a new ArrayList with that element'() {
        when:
        def code = list.wrap(listOf(TypeUse.nonNull(type)), ctx).render(Rendering.of('x'))

        then:
        0 * _

        expect:
        code.toString() == 'new java.util.ArrayList<>(java.util.Collections.singletonList(x))'
    }

    def 'a copy is an ArrayList'() {
        expect:
        Rendering.text(list.copy(listOf(TypeUse.nonNull(type)), ctx).get(), Rendering.of('x')) == 'new java.util.ArrayList<>(x)'
    }

    def 'a wrapper and a copy with a diamond take their type from the place'() {
        def target = listOf(TypeUse.nonNull(type))

        expect:
        list.wrap(target, ctx).form() == Codegen.Form.INFERRED
        list.copy(target, ctx).get().form() == Codegen.Form.INFERRED
    }

    def 'each operation gives a list that refuses a change to a target that is marked as unmodifiable'() {
        TypeElement declaration = Mock()
        Name name = Mock()
        TypeMirror collection = Mock()
        def target = TypeUse.nonNull(collection, TypeUse.nonNull(type)).withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def copy = list.copy(target, ctx)
        def copied = copy.map { it.render(Rendering.of('x')) }
        def wrapped = list.wrap(target, ctx).render(Rendering.of('x'))
        def closed = list.close('java.util.stream.Stream', target, ctx).map { it.render(Rendering.of('s')) }

        then:
        4 * ctx.asTypeElement { it.type.is(collection) } >> Optional.of(declaration)
        4 * declaration.qualifiedName >> name
        4 * name.toString() >> 'java.util.List'
        4 * ctx.kind(TypeUse.nonNull(type)) >> TypeKind.DECLARED
        4 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        copy.get().form() == Codegen.Form.EXPRESSION
        copied.get().toString() == 'java.util.Collections.<p.T>unmodifiableList(new java.util.ArrayList<>(x))'
        wrapped.toString() == 'java.util.Collections.<p.T>singletonList(x)'
        closed.map { CodeBlock.of('$L\n', it).toString() }.get().startsWith('java.util.Collections.<p.T>unmodifiableList(s')
    }

    private TypeUse listOf(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
