package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The cheapest rule of each goal, on graphs with more premises than one and with cycles.
 */
@Tag('unit')
class CostSettlerSpec extends Specification {

    @Subject
    CostSettler settler = new CostSettler()

    GoalNode root = node(number: 0)
    GoalNode left = node(number: 1)
    GoalNode right = node(number: 2)
    Premise premise = Premise.from(type('A'))

    def 'each goal gets its cheapest rule, whatever the order of the goals'() {
        land(root, rule('direct', 10))
        def composed = land(root, rule('composed', 1, premise, Premise.from('other', type('A'))), [left, right])
        land(left, rule('left', 2))
        land(right, rule('right', 3))

        when:
        settler.settle(goals.collect { [root, left, right][it] })

        then:
        0 * _

        expect:
        root.winner.is(composed)
        root.cost == Cost.finite(0, 6, 0)

        where:
        goals << [[0, 1, 2], [2, 1, 0]]
    }

    def 'a chain of three methods and an unboxing wins over a last resort'() {
        def first = node(number: 3)
        def second = node(number: 4)
        def resort = land(root, rule('resort', Weights.LAST_RESORT))
        def chain = land(root, rule('third', Weights.STEP_METHOD, premise), [left])
        land(left, rule('second', Weights.STEP_METHOD, premise), [right])
        land(right, rule('first', Weights.STEP_METHOD, premise), [first])
        land(first, rule('unbox', Weights.STEP, premise), [second])
        land(second, rule('source', 0))

        when:
        settler.settle([root, left, right, first, second])

        then:
        0 * _

        expect:
        root.winner.is(chain)
        !root.winner.is(resort)
    }

    def 'a cycle without an exit reaches no goal'() {
        land(left, rule('there', 1, premise), [right])
        land(right, rule('back', 1, premise), [left])

        when:
        settler.settle([left, right])

        then:
        0 * _

        expect:
        !left.reached
        !right.reached
    }

    def 'a cycle with an exit reaches both goals'() {
        land(left, rule('there', 1, premise), [right])
        land(right, rule('back', 1, premise), [left])
        def exit = land(right, rule('exit', 5))

        when:
        settler.settle([left, right])

        then:
        0 * _

        expect:
        right.winner.is(exit)
        left.cost == Cost.finite(0, 6, 0)
    }

    def 'two rules with the same cost are both cheapest'() {
        def one = land(root, rule('one', 1))
        def other = land(root, rule('one', 1), [], SecondStrategy)
        land(root, rule('dear', 2))

        when:
        settler.settle([root])

        then:
        0 * _

        expect:
        settler.cheapest(root) == [one, other]
    }

    def 'a rule whose own plan needs the goal is no alternative'() {
        def base = land(root, rule('base', 1))
        land(left, rule('there', 0, premise), [root])
        land(root, rule('around', 0, premise), [left])

        when:
        settler.settle([root, left])

        then:
        0 * _

        expect:
        settler.cheapest(root) == [base]
    }

    def 'behind a rule are the goals of the cheapest plans of its premises'() {
        def subject = land(root, rule('composed', 1, premise), [left])
        left.settle(land(left, rule('left', 1, premise), [right]))
        right.settle(land(right, rule('right', 1)))

        expect:
        settler.behind(subject) == [left, right] as Set
    }
}
