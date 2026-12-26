package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.GoalKey
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.graph.Binding.NONE
import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.type

/** The keys of the two goals into which a named method divides a mapping. */
@Tag('unit')
class NamedGoalsSpec extends Specification {

    GoalFactory goals = Mock()
    @Subject
    NamedGoals named = new NamedGoals(goals)

    def 'the argument has the binding without the name'() {
        def goal = key(source: type('S'), binding: binding(path: ['s']).withUsing(Optional.of('conv')))
        def raised = key(source: type('S'), ceiling: 2)
        def typed = key(source: type('S'), target: type('P'), binding: binding(path: ['t']))

        when:
        def argument = named.argument(goal, type('P'))

        then:
        1 * goals.raised(goal, type('P')) >> raised
        1 * goals.to(raised, type('P')) >> typed
        1 * goals.known(binding(path: ['s'])) >> NONE
        0 * _

        expect:
        argument == key(source: type('S'), target: type('P'))
    }

    def 'the result is the source of a goal without declarations, and it keeps the ambient inputs only'() {
        def person = input('person', type('Person'))
        def zone = input('zone', type('Zone'), true)
        def goal = key(source: type('S'), path: ['x'], inputs: inputs(person, zone),
                chain: GoalKey.Chain.STEP, caller: resolved(method('map', type('T').type)),
                binding: binding().withUsing(Optional.of('conv')))

        when:
        def result = named.result(goal, type('R'))

        then:
        1 * goals.raised(goal, type('R')) >> goal
        0 * _

        expect:
        result == key(source: type('R'), inputs: inputs(zone), caller: goal.caller.get())
                .toBuilder().returnedBy(Optional.of('conv')).build()
    }
}
