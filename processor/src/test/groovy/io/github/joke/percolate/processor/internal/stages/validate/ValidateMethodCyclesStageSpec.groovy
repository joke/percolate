package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Generated methods that call each other without an end.
 */
@Tag('unit')
class ValidateMethodCyclesStageSpec extends Specification {

    MapperContext context = Mock()
    @Subject
    ValidateMethodCyclesStage stage = new ValidateMethodCyclesStage(new PlanWalk())

    ExecutableElement one = method('one', type('B').type, param('a', type('A').type))
    ExecutableElement two = method('two', type('A').type, param('b', type('B').type))

    def calling(final ExecutableElement caller, final ExecutableElement callee, final Map values = [:]) {
        def root = node(caller: values.containsKey('caller') ? values.caller : resolved(caller))
        root.settle(land(root, rule('call').calling(call(callee, values.receiver ?: io.github.joke.percolate.spi.ThisReceiver.INSTANCE))))
        plan(caller, root)
    }

    def 'two methods that call each other with their whole sources are one error'() {
        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        2 * context.plans >> [calling(one, two), calling(two, one)]
        1 * context.report(Diagnostic.error(
                Subjects.none(),
                'one(A), two(B) call each other without an end, because no call reads a part of its source. Likely'
                        + ' missing: a conversion method for the element types'))
        0 * _
    }

    def 'two separate cycles are two errors'() {
        ExecutableElement three = method('three', type('D').type, param('c', type('C').type))
        ExecutableElement four = method('four', type('C').type, param('d', type('D').type))
        def plans = [calling(one, two), calling(two, one), calling(three, four), calling(four, three)]

        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        3 * context.plans >> plans
        1 * context.report({ Diagnostic it -> it.message.startsWith('one(A), two(B) call each other') })
        1 * context.report({ Diagnostic it -> it.message.startsWith('four(D), three(C) call each other') })
        0 * _
    }

    def 'a mapper with errors is not checked'() {
        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> true
        0 * _
    }

    def 'a call that reads a part of the source, or of a used type, or of no generated method, is no edge'() {
        def plans = [
            calling(one, two, [caller: null]),
            calling(two, one, [receiver: new FieldReceiver('f', 0)]),
        ]

        when:
        def calls = stage.endlessCalls(plans)

        then:
        0 * _

        expect:
        calls.vertexSet() == [one, two] as Set
        calls.edgeSet().empty
        stage.endlessCalls([calling(one, method('other', null))]).edgeSet().empty
    }

    def 'a single call is no cycle'() {
        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        1 * context.plans >> [calling(one, two)]
        0 * _
    }
}
