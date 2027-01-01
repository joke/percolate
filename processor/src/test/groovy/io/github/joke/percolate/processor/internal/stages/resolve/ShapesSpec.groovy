package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.construction.Construction
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.construction.Shape
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.type

/** How a type is built: the shape with the lowest order. */
@Tag('unit')
class ShapesSpec extends Specification {

    ResolveCtx ctx = Mock()
    Construction first = Mock()
    Construction second = Mock()
    Shapes shapes = new Shapes([first, second])
    def target = type('T')

    static Shape shape(final int order) {
        Shape.of(order, []) { null }
    }

    def 'the shape with the lowest order is the form, with its extension'() {
        def builder = shape(Shape.BUILDER)

        when:
        def form = shapes.of(target, ctx)

        then:
        1 * first.constructions(target, ctx) >> Stream.of(shape(Shape.SETTERS))
        1 * second.constructions(target, ctx) >> Stream.of(builder)
        0 * _

        expect:
        form.get().shape.is(builder)
        form.get().strategy == second.getClass()
    }

    def 'a type without a shape has no form'() {
        when:
        def form = shapes.of(target, ctx)

        then:
        1 * first.constructions(target, ctx) >> Stream.empty()
        1 * second.constructions(target, ctx) >> Stream.empty()
        0 * _

        expect:
        form.empty
    }

    def 'two shapes of the lowest order are refused and name the strategies'() {
        when:
        def form = shapes.of(target, ctx)

        then:
        1 * first.constructions(target, ctx) >> Stream.of(shape(Shape.BUILDER))
        1 * second.constructions(target, ctx) >> Stream.of(shape(Shape.BUILDER), shape(Shape.SETTERS))
        1 * ctx.simpleName(target) >> 'T'
        0 * _

        expect:
        def names = [first.getClass().name, second.getClass().name].sort()
        form.get().shape.order == Shape.BUILDER
        form.get().shape.refusal == Optional.of(
                "the extensions ${names[0]} and ${names[1]} both say how T is built".toString())
    }
}
