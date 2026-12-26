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
 * The goals that keep a method without a plan.
 */
@Tag('unit')
class UnreachedGoalsSpec extends Specification {

    @Subject
    UnreachedGoals goals = new UnreachedGoals(new PlanWalk())

    def root = node()
    def first = node(number: 1)
    def second = node(number: 2)
    def reached = node(number: 3)
    Spot spot = Spot.root('map()')

    def setup() {
        reached.settle(land(reached, rule('leaf')))
        land(root, rule('a', 1, Premise.member('x', type('A')), Premise.member('y', type('B'))), [first, reached])
        land(first, rule('b', 1, Premise.member('z', type('C'))), [second])
    }

    def 'each unreached goal is found nearest first, with the first place that asks it'() {
        when:
        def found = goals.below(root, spot)

        then:
        0 * _

        expect:
        found.keySet() as List == [root, first, second]
        found[second].label() == 'tgt[x.z]'
    }

    def 'the closest miss follows the first goal without a plan of the first rule'() {
        when:
        def miss = goals.closest(root, spot)

        then:
        0 * _

        expect:
        miss.goal.is(second)
        miss.spot.label() == 'tgt[x.z]'
    }

    def 'a cycle of goals without a plan ends'() {
        def a = node(number: 4)
        def b = node(number: 5)
        land(a, rule('there', 1, Premise.from(type('A'))), [b])
        land(b, rule('back', 1, Premise.from(type('A'))), [a])

        expect:
        goals.closest(a, spot).goal != null
        goals.below(a, spot).keySet() as List == [a, b]
    }

    def 'a goal without a rule is itself the miss'() {
        def lonely = node(number: 6)

        expect:
        goals.closest(lonely, spot).goal.is(lonely)
        goals.next(new UnreachedGoals.Miss(lonely, spot)).empty
    }

    def 'without a selection on the way, the reasons start at the root'() {
        expect:
        goals.starts(root, spot) == [new UnreachedGoals.Miss(root, spot)]
        !goals.isSelection(root)
        !goals.isSelection(node(number: 6))
    }

    def 'below a selection, the reasons start at each body without a plan'() {
        def outer = node(number: 7)
        def selection = node(number: 8)
        def dog = node(number: 9)
        def cat = node(number: 10)
        land(outer, rule('around', 1, Premise.from(type('A'))), [selection])
        land(selection,
                rule('select', 1, Premise.branch(type('Dog'), type('A')), Premise.branch(type('Cat'), type('A')),
                        Premise.from(type('A'))),
                [dog, cat, reached])

        when:
        def starts = goals.starts(outer, spot)

        then:
        0 * _

        expect:
        goals.isSelection(selection)
        starts*.goal == [dog, cat]
    }

    def 'a cycle of goals without a selection ends at the root'() {
        def a = node(number: 11)
        def b = node(number: 12)
        land(a, rule('there', 1, Premise.from(type('A'))), [b])
        land(b, rule('back', 1, Premise.from(type('A'))), [a])

        expect:
        goals.starts(a, spot)*.goal == [a]
    }
}
