package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * One rule of a goal, its cost, and the goal that it belongs to.
 */
@Tag('unit')
class RuleNodeSpec extends Specification {

    GoalNode goal = node()
    Premise premise = Premise.from(type('A'))

    def 'a goal without a rule is not reached and costs without limit'() {
        expect:
        !goal.reached
        goal.cost == Cost.INFINITE
    }

    def 'a settled goal has the cost of its cheapest rule'() {
        def cheapest = land(goal, rule('a', 3))

        when:
        goal.settle(cheapest)

        then:
        0 * _

        expect:
        goal.reached
        goal.winner.is(cheapest)
        goal.cost == Cost.finite(0, 3, 0)
    }

    def 'a rule is reached only if each goal that it needs is reached'() {
        def needed = node(number: 1)
        def subject = land(goal, rule('a', 1, premise, Premise.source(type('B'))), [needed])

        expect:
        !subject.reached
        subject.needs().collect() == [needed]
        needed.users == [subject]

        when:
        needed.settle(land(needed, rule('b', 1)))

        then:
        0 * _

        expect:
        subject.reached
    }

    def 'a rule pays for each use of a goal and adds its own partial step'() {
        def needed = node(number: 1)
        needed.settle(land(needed, rule('b', 2)))
        def subject = land(goal, rule('a', 1, premise, premise).withPartial(true), [needed, needed])

        expect:
        subject.cost() == Cost.finite(1, 5, 0)
    }

    def 'a conversion below a default costs slightly more'() {
        def below = node(argument: argument, path: path)
        def subject = land(below, rule('a', weight))

        expect:
        subject.weight() == weight + (more ? Weights.TIE_BREAK : 0)
        subject.conversionForDefault == more

        where:
        argument | path  | weight        || more
        true     | []    | Weights.STEP  || true
        false    | []    | Weights.STEP  || false
        true     | ['a'] | Weights.STEP  || false
        true     | []    | Weights.NOOP  || false
    }

    def 'a call of a used type has the position of that type as its origin'() {
        def candidate = call(method('map', null), new FieldReceiver('field', 2))

        expect:
        land(goal, rule('a').calling(candidate)).origin() == 2
        land(goal, rule('a').calling(call(method('map', null)))).origin() == 0
        land(goal, rule('a')).origin() == 0
    }
}
