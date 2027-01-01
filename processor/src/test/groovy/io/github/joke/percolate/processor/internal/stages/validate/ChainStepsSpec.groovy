package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.construction.Shape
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
    ChainSteps steps = new ChainSteps(shapes, new GapRoutes())

    Spot root = Spot.root('map()')
    Spot x = root.member('x')

    def 'the links of one place are one step, with its types and the way it is built'() {
        def goal = node(target: type('T'))
        def middle = node(number: 1, target: type('G'))
        def gap = node(number: 2, source: type('S'), target: type('G'))
        def build = land(goal, rule('build', 1, Premise.member('x', type('M'))), [middle])
        def read = land(middle, rule('convert', 1, Premise.from(type('G'))), [gap])
        def chain = new GapChain.Chain([
                new GapChain.Link(goal, root, Optional.of(build)),
                new GapChain.Link(middle, x, Optional.of(read)),
                new GapChain.Link(gap, x, Optional.empty()),
        ], 0)

        when:
        def found = steps.of(context, [chain])

        then:
        1 * context.resolveCtx >> null
        0 * _

        expect:
        found*.place == ['the return value', "the target 'x'"]
        found*.types == ['T', 'G from S']
        found*.builtBy == [Optional.of('by build'), Optional.empty()]
        found*.subjects == [[], []]
    }

    def 'each gap of several chains is a step of its own'() {
        def first = new GapChain.Link(node(number: 1), x, Optional.empty())
        def second = new GapChain.Link(node(number: 2, target: type('B')), root.member('y'), Optional.empty())

        expect:
        steps.of(context, [new GapChain.Chain([first], 0), new GapChain.Chain([second], 0)])*.place == ["the target 'x'", "the target 'y'"]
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

    def 'two values at one spot are two steps: the content of a presence type and a branch'() {
        def optional = new GapChain.Link(node(target: type('Optional')), x, Optional.empty())
        def content = new GapChain.Link(node(number: 1, target: type('M')), x, Optional.empty())

        expect:
        steps.of(context, [new GapChain.Chain([optional, content], 0)])*.types == ['Optional', 'M']
    }

    def 'what two chains share is one step'() {
        def top = new GapChain.Link(node(), root, Optional.empty())
        def first = new GapChain.Link(node(number: 1), x, Optional.empty())
        def second = new GapChain.Link(node(number: 2, target: type('B')), root.member('y'), Optional.empty())

        expect:
        steps.of(context, [new GapChain.Chain([top, first], 0), new GapChain.Chain([top, second], 0)])*.place ==
                ['the return value', "the target 'x'", "the target 'y'"]
    }

    def 'the parent of a place is the last link on the path above it, not one of a different branch of the path'() {
        def top = new GapChain.Link(node(), root, Optional.empty())
        def other = new GapChain.Link(node(number: 1), root.member('y'), Optional.empty())

        expect:
        steps.declaring([top, other], x.member('z')) == Optional.of(top)
        steps.declaring([top, other], root.member('y').member('z')) == Optional.of(other)
        steps.declaring([top], root).empty
    }

    def 'a link inside of an element is not above the list, and is above a member of the element'() {
        def top = new GapChain.Link(node(), root, Optional.empty())
        def element = new GapChain.Link(node(number: 1), x.part('element'), Optional.empty())

        expect:
        steps.declaring([top, element], x) == Optional.of(top)
        steps.declaring([top, element], x.part('element').member('y')) == Optional.of(element)
    }

    def 'a premise without code of its own says in words how the value is built: #expected'() {
        expect:
        steps.words(premise) == expected

        where:
        premise                               | expected
        Premise.each('element', type('A'), type('B'))| Optional.of('element by element')
        Premise.each('key', type('A'), type('B'))| Optional.of('entry by entry')
        Premise.present(type('A'), type('B'))          | Optional.of('from the value inside')
        Premise.branch('branch1', type('A'), type('B'))| Optional.of('by one branch for each subtype')
        Premise.member('x', type('A'))        | Optional.empty()
    }

    def 'a step names each route that needs the same next place'() {
        def goal = node()
        def needed = node(number: 1)
        def build = land(goal, rule('a build', 1, Premise.member('x', type('A'))), [needed])
        land(goal, rule('b build', 1, Premise.member('x', type('A'))), [needed])

        expect:
        steps.how(goal, build) == 'by a build or b build'
    }

    def 'two spots are one place if their path, their parts and their argument are equal: #cause'() {
        expect:
        steps.isAt(root.member('x'), other) == expected

        where:
        cause              | other                                                   | expected
        'the same'         | Spot.root('map()').member('x')                          | true
        'another path'     | Spot.root('map()').member('y')                          | false
        'another part'     | new Spot('map()', ['element'], ['x'], ['x'], true)      | false
        'another argument' | new Spot('map()', [], ['x'], ['x'], true, 'p')          | false
    }
}
