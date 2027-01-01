package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.construction.Shape
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The decline of the engine for a form that it cannot use.
 */
@Tag('unit')
class UnusableShapeSpec extends Specification {

    MapperContext context = Mock()
    ResolveCtx resolveCtx = Mock()
    Shapes shapes = Mock()

    @Subject
    UnusableShape unusable = new UnusableShape(shapes)

    def 'a form that needs parts is declined, with the names of the parts'() {
        def goal = node(target: type('T'))
        def shape = Shape.of(Shape.CONSTRUCTOR, [Property.required('a', type('A')), Property.optional('b', type('B'))]) { null }

        when:
        def decline = unusable.of(context, goal).get()

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * shapes.of(goal.goal.target, resolveCtx) >> Optional.of(new Shapes.Form(null, shape))
        0 * _

        expect:
        decline.route == 'building T'
        decline.reason == "nothing supplies 'a'"
        decline.correction == Optional.of("Name 'a' of T with @Map")
    }

    def 'a target with declared parts is built from them, so nothing is declined'() {
        expect:
        unusable.of(context, node(binding: binding(members: [x: binding()]))).empty
    }

    def 'a type without a form, or with a form without needed parts, is not declined: #name'() {
        def goal = node(target: type('T'))

        when:
        def decline = unusable.of(context, goal)

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * shapes.of(goal.goal.target, resolveCtx) >> form
        0 * _

        expect:
        decline.empty

        where:
        name       | form
        'no form'  | Optional.empty()
        'optional' | Optional.of(new Shapes.Form(null, Shape.of(Shape.CONSTRUCTOR, []) { null }))
    }
}
