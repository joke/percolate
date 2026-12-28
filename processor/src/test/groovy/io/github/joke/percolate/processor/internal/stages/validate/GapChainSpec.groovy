package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.spi.Premise
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The chain from the result of a method to the gap.
 */
@Tag('unit')
class GapChainSpec extends Specification {

    @Subject
    GapChain chains = new GapChain(new PlanWalk(), new GapRoutes())

    Spot spot = Spot.root('map()')

    def 'the chain follows one route at each goal up to the gap'() {
        def root = node()
        def middle = node(number: 1)
        def gap = node(number: 2)
        land(root, rule('a', 1, Premise.member('x', type('A'))), [middle])
        land(middle, rule('b', 1, Premise.member('y', type('B'))), [gap])

        when:
        def found = chains.of(root, spot)

        then:
        0 * _

        expect:
        found.size() == 1
        found[0].links*.goal == [root, middle, gap]
        found[0].end().spot.label() == 'tgt[x.y]'
        found[0].top().goal == root
    }

    def 'the chain ends where two routes divide, whatever their order: #order'() {
        def root = node()
        order.each { land(root, rule(it, 1, Premise.member(it, type('A'))), [node(number: it == 'a' ? 1 : 2)]) }

        expect:
        chains.of(root, spot)*.links*.goal == [[root]]

        where:
        order << [['a', 'b'], ['b', 'a']]
    }

    def 'a cycle ends the chain'() {
        def a = node(number: 1)
        def b = node(number: 2)
        land(a, rule('there', 1, Premise.member('x', type('A'))), [b])
        land(b, rule('back', 1, Premise.member('y', type('A'))), [a])

        expect:
        chains.of(a, spot)[0].links*.goal == [a, b]
    }

    def 'below a selection there is one chain for each branch without a plan'() {
        def outer = node()
        def selection = node(number: 1)
        def dog = node(number: 2)
        def cat = node(number: 3)
        def reached = node(number: 4)
        reached.settle(land(reached, rule('leaf')))
        land(outer, rule('around', 1, Premise.member('x', type('A'))), [selection])
        land(selection,
                rule('select', 1, Premise.branch(type('Dog'), type('A')), Premise.branch(type('Cat'), type('A')),
                        Premise.from(type('A'))),
                [dog, cat, reached])

        when:
        def found = chains.of(outer, spot)

        then:
        0 * _

        expect:
        found*.links*.goal == [[outer, selection, dog], [outer, selection, cat]]
        found*.top()*.goal == [dog, cat]
    }
}
