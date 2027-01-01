package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.conversion.Premise
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.BiConsumer

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The walk that gives each goal the place it is asked from.
 */
@Tag('unit')
class PlanWalkSpec extends Specification {

    @Subject
    PlanWalk walk = new PlanWalk()

    BiConsumer<GoalNode, Spot> consumer = Mock()
    Spot spot = Spot.root('map()')
    GoalNode root = node()
    GoalNode needed = node(number: 1)

    def 'each needed goal gets the place of its premise'() {
        def subject = land(root, rule('a', 1, Premise.member('name', type('A')), Premise.source(type('B'))), [needed])

        when:
        walk.operands(root, subject, spot, consumer)

        then:
        1 * consumer.accept(needed, spot.member('name'))
        0 * _
    }

    def 'the rest of a source path stands at the place of the path'() {
        def reading = node(path: ['a'])
        def subject = land(reading, rule('a', 1, Premise.member('name', type('A'))), [needed])

        when:
        walk.operands(reading, subject, spot, consumer)

        then:
        1 * consumer.accept(needed, spot)
        0 * _
    }

    def 'the chosen walk follows only the winning rules'() {
        def winner = land(root, rule('a', 1, Premise.member('name', type('A'))), [needed])
        land(root, rule('b', 9, Premise.member('other', type('A'))), [node(number: 2)])
        needed.settle(land(needed, rule('c', 1)))
        root.settle(winner)
        def top = Spot.root('map(A)')

        when:
        walk.chosen(plan(method('map', null, param('a', type('A').type)), root), consumer)

        then:
        1 * consumer.accept(root, top)
        1 * consumer.accept(needed, top.member('name'))
        0 * _
    }
}
