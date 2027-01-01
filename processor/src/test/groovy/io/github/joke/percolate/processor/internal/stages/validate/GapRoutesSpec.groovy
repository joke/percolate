package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.conversion.Premise
import static io.github.joke.percolate.processor.test.FakeElements.param
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Which routes of a goal an author can act on, and which one alone leads further.
 */
@Tag('unit')
class GapRoutesSpec extends Specification {

    @Subject
    GapRoutes routes = new GapRoutes()

    def 'a method of the author, a given value and a step into parts are shown, and a bare conversion is not'() {
        def goal = node(path: [])
        def missing = node(number: 1)
        def reached = node(number: 2)
        reached.settle(land(reached, rule('leaf')))
        def call = land(goal, rule('call', 1, Premise.from(type('B'))).calling(call(method('conv', null))), [missing])
        def given = land(goal, rule('given', 1, Premise.from('a', type('A')), Premise.from('b', type('B'))), [reached, missing])
        def parts = land(goal, rule('parts', 1, Premise.member('x', type('B'))), [missing])
        def bare = land(goal, rule('bare', 1, Premise.from(type('B'))), [missing])

        expect:
        routes.shown(goal) == [call, given, parts]
        !routes.isShown(goal, bare)
    }

    def 'the shown routes are the same in both orders of the rules'() {
        def one = node()
        def other = node()
        def labels = ['b', 'a']
        labels.each { land(one, rule(it)) }
        labels.reverse().each { land(other, rule(it)) }
        land(one, rule('a'), [], SecondStrategy)
        land(other, rule('a'), [], SecondStrategy)

        expect:
        routes.shown(one)*.rule*.label == routes.shown(other)*.rule*.label
        routes.shown(one)*.rule*.label == ['a', 'b', 'a']
    }

    def 'one route with one unreached place leads further, whatever the order'() {
        def goal = node()
        def missing = node(number: 1)
        def bare = land(goal, rule('bare', 1, Premise.from(type('B'))), [node(number: 2)])
        def part = land(goal, rule('parts', 1, Premise.member('x', type('B'))), [missing])

        expect:
        routes.leading(goal) == Optional.of(part)
        bare != part
    }

    def 'two routes to two places divide the chain, so none leads'() {
        def goal = node()
        land(goal, rule('a', 1, Premise.member('x', type('B'))), [node(number: 1)])
        land(goal, rule('b', 1, Premise.member('x', type('C'))), [node(number: 2)])

        expect:
        routes.leading(goal).empty
    }

    def 'two routes to one place lead there'() {
        def goal = node()
        def missing = node(number: 1)
        def first = land(goal, rule('a', 1, Premise.member('x', type('B'))), [missing])
        land(goal, rule('b', 1, Premise.member('x', type('B'))), [missing])

        expect:
        routes.leading(goal) == Optional.of(first)
    }

    def 'an intermediate value is a place only below a path or in a built target: #name'() {
        def goal = node(path: path)
        def needed = node(number: 1, binding: built ? binding(members: [x: binding()]) : binding())
        def landed = land(goal, rule('a', 1, Premise.from(type('B'))), [needed])

        expect:
        routes.isPlace(goal, landed.operands[0]) == place

        where:
        name    | path  | built | place
        'root'  | []    | false | false
        'path'  | ['a'] | false | true
        'built' | []    | true  | true
    }

    def 'the rules that are not shown and the declines without a correction are counted'() {
        def goal = node()
        land(goal, rule('bare', 1, Premise.from(type('B'))), [node(number: 1)])
        goal.declines.add(Decline.of('a', 'no'))
        goal.declines.add(Decline.of('b', 'no').correcting('add'))

        expect:
        routes.hidden(goal) == 2
    }

    def 'two methods of one name are sorted by their parameters, whatever their order: #order'() {
        def goal = node()
        order.each { land(goal, rule('conv').calling(call(method('conv', null, param('a', type(it).type))))) }

        expect:
        routes.shown(goal).collect { routes.called(it) } == ['conv(A)', 'conv(B)']

        where:
        order << [['A', 'B'], ['B', 'A']]
    }

    def 'a rule that calls nothing has no method that tells it apart'() {
        expect:
        routes.called(land(node(), rule('build'))) == ''
    }

    def 'the routes alike are those that need the same one place'() {
        def goal = node()
        def needed = node(number: 1)
        def first = land(goal, rule('a', 1, Premise.member('x', type('B'))), [needed])
        def second = land(goal, rule('b', 1, Premise.member('x', type('B'))), [needed])
        land(goal, rule('c', 1, Premise.member('x', type('C'))), [node(number: 2)])
        def both = land(goal, rule('d', 1, Premise.member('x', type('B')), Premise.member('y', type('C'))),
                [needed, node(number: 3)])

        expect:
        routes.alike(goal, first) == [first, second]
        routes.alike(goal, both) == [both]
    }
}
