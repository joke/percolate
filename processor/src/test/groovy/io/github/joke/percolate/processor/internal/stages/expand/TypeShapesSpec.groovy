package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Sequence
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/** What the structure rule asks about a type. */
@Tag('unit')
class TypeShapesSpec extends Specification {

    ResolveCtx ctx = Mock()
    @Subject
    TypeShapes shapes = new TypeShapes(ctx)

    def 'a presence type is readable if it gives its value without blocking: #readable'() {
        Presence presence = Mock()

        when:
        def result = shapes.isReadable(nullable('Box'))

        then:
        1 * ctx.containerOf(type('Box')) >> Optional.of(new ContainerView(presence, type('Box', type('A'))))
        1 * presence.valueOrNull(CodeBlock.of('')) >> (readable ? Optional.of(CodeBlock.of('x')) : Optional.empty())
        0 * _

        expect:
        result == readable

        where:
        readable << [true, false]
    }

    def 'each type that is no presence type is readable: #contained'() {
        Sequence sequence = Mock()

        when:
        def result = shapes.isReadable(type('A'))

        then:
        1 * ctx.containerOf(type('A')) >>
                (contained ? Optional.of(new ContainerView(sequence, type('A'))) : Optional.empty())
        0 * _

        expect:
        result

        where:
        contained << [true, false]
    }
}
