package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Shape
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The places of a chain.
 */
@Tag('unit')
class ChainStepsSpec extends Specification {

    MapperContext context = Mock()
    ResolveCtx resolveCtx = Mock()
    Shapes shapes = Mock()

    @Subject
    ChainSteps steps = new ChainSteps(shapes)

    Spot root = Spot.root('map()')
    Spot x = root.member('x')

    def 'the links of one place are one step, with its types and the way it is built'() {
        def goal = node(target: type('T'))
        def middle = node(number: 1, target: type('M'))
        def gap = node(number: 2, source: type('S'), target: type('G'))
        def build = land(goal, rule('build', 1, Premise.member('x', type('M'))), [middle])
        def read = land(middle, rule('convert', 1, Premise.from(type('G'))), [gap])
        def chain = new GapChain.Chain([
                new GapChain.Link(goal, root, Optional.of(build)),
                new GapChain.Link(middle, x, Optional.of(read)),
                new GapChain.Link(gap, x, Optional.empty()),
        ], 0)

        when:
        def found = steps.of(context, chain, [chain.end()])

        then:
        1 * context.resolveCtx >> null
        0 * _

        expect:
        found*.place == ['the return value', "the target 'x'"]
        found*.types == ['T', 'G from S']
        found*.builtBy == [Optional.of('build'), Optional.empty()]
        found*.subjects == [[], []]
    }

    def 'a gap that is not the end of the chain is a step of its own'() {
        def goal = node()
        def first = new GapChain.Link(node(number: 1), x, Optional.empty())
        def second = new GapChain.Link(node(number: 2, target: type('B')), root.member('y'), Optional.empty())
        def chain = new GapChain.Chain([new GapChain.Link(goal, root, Optional.empty()), first], 0)

        expect:
        steps.of(context, new GapChain.Chain([first], 0), [first, second])*.place == ["the target 'x'", "the target 'y'"]
    }

    def 'the property of a place is declared where the class of its parent says'() {
        io.github.joke.percolate.spi.Subject declared = Mock()
        def goal = node(target: type('T'))
        land(goal, rule('build', 1, Premise.member('x', type('M'))), [node(number: 1)])
        def parent = new GapChain.Link(goal, root, Optional.empty())
        def shape = Shape.of(Shape.CONSTRUCTOR, [Property.required('x', type('M')).at(declared)]) { null }

        when:
        def found = steps.property(context, parent, x)

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * shapes.of(goal.goal.target, resolveCtx) >> Optional.of(new Shapes.Form(null, shape))
        0 * _

        expect:
        found == Optional.of(declared)
    }

    def 'a goal without a member of the name declares no property'() {
        def goal = node()
        land(goal, rule('convert', 1, Premise.from(type('A'))), [node(number: 1)])

        expect:
        steps.property(context, new GapChain.Link(goal, root, Optional.empty()), x).empty
    }

    def 'a method of the author is named by its signature, else a rule by its label'() {
        def goal = node()

        expect:
        steps.builtBy(land(goal, rule('each'))) == 'each'
        steps.builtBy(land(goal, rule('call').calling(call(method('conv', null))))) == 'conv()'
    }
}
