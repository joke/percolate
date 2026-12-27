package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.Modifiability
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import javax.lang.model.element.Name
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

    def 'it matches a List only: #matches'() {
        when:
        def result = list.matches(type, ctx)

        then:
        1 * ctx.isList(type) >> matches
        0 * _

        expect:
        result == matches

        where:
        matches << [true, false]
    }

    def 'the declaration is that of java.util.List, if there is one'() {
        when:
        def result = list.erasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.List') >> found
        0 * _

        expect:
        result == Optional.ofNullable(found)

        where:
        found << [Mock(TypeElement), null]
    }

    def 'it opens a stream of its elements'() {
        expect:
        list.intermediate() == 'java.util.stream.Stream'
        CodeBlock.of('$L\n', list.open(CodeBlock.of('x'))).toString() == 'x.stream()\n'
    }

    def 'it collects the elements of a stream only: #intermediate'() {
        def target = listOf(TypeUse.nonNull(type))

        when:
        def closed = list.close(intermediate, CodeBlock.of('s'), target, ctx)

        then:
        asked * ctx.kind(type) >> TypeKind.DECLARED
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
        def code = list.wrap(CodeBlock.of('x'), listOf(TypeUse.nonNull(type)), ctx)

        then:
        0 * _

        expect:
        code.toString() == 'new java.util.ArrayList<>(java.util.Collections.singletonList(x))'
    }

    def 'a copy is an ArrayList'() {
        expect:
        list.copy(CodeBlock.of('x'), listOf(TypeUse.nonNull(type)), ctx).get().toString() == 'new java.util.ArrayList<>(x)'
    }

    def 'each operation gives a list that refuses a change to a target that is marked as unmodifiable'() {
        TypeElement declaration = Mock()
        Name name = Mock()
        TypeMirror collection = Mock()
        def target = TypeUse.nonNull(collection, TypeUse.nonNull(type)).withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def copied = list.copy(CodeBlock.of('x'), target, ctx)
        def wrapped = list.wrap(CodeBlock.of('x'), target, ctx)
        def closed = list.close('java.util.stream.Stream', CodeBlock.of('s'), target, ctx)

        then:
        3 * ctx.asTypeElement(collection) >> Optional.of(declaration)
        3 * declaration.qualifiedName >> name
        3 * name.toString() >> 'java.util.List'
        4 * ctx.kind(type) >> TypeKind.DECLARED
        4 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        copied.get().toString() == 'java.util.Collections.<p.T>unmodifiableList(new java.util.ArrayList<>(x))'
        wrapped.toString() == 'java.util.Collections.<p.T>singletonList(x)'
        closed.map { CodeBlock.of('$L\n', it).toString() }.get().startsWith('java.util.Collections.<p.T>unmodifiableList(s')
    }

    private TypeUse listOf(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
