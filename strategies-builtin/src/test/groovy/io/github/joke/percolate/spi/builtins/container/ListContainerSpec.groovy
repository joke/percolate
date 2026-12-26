package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.ArrayTypeName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.lib.javapoet.TypeName
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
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
        def closed = list.close(intermediate, CodeBlock.of('s'), TypeUse.nonNull(type), ctx)

        expect:
        closed.map { CodeBlock.of('$L\n', it).toString() } == expected

        where:
        intermediate                  | expected
        'java.util.stream.Stream'     | Optional.of('s.collect(java.util.stream.Collectors.toList())\n')
        'reactor.core.publisher.Flux' | Optional.empty()
    }

    def 'one value becomes a List with that element'() {
        when:
        def code = list.wrap(CodeBlock.of('x'), TypeUse.nonNull(type), ctx)

        then:
        1 * ctx.isArray(type) >> false
        0 * _

        expect:
        code.toString() == 'java.util.List.of(x)'
    }

    def 'one array is one element, and not the elements'() {
        when:
        def code = list.wrap(CodeBlock.of('x'), TypeUse.nonNull(type), ctx)

        then:
        1 * ctx.isArray(type) >> true
        1 * type.accept({ it instanceof TypeVisitor }, null) >> ArrayTypeName.of(TypeName.INT)
        0 * _

        expect:
        code.toString() == 'java.util.List.<int[]>of(x)'
    }

    def 'an element that can be null needs a factory that takes null'() {
        when:
        def code = list.wrap(CodeBlock.of('x'), TypeUse.nullable(type), ctx)

        then:
        0 * _

        expect:
        code.toString() == 'java.util.Collections.singletonList(x)'
    }

    def 'a copy is an ArrayList'() {
        expect:
        list.copy(CodeBlock.of('x')).get().toString() == 'new java.util.ArrayList<>(x)'
    }
}
