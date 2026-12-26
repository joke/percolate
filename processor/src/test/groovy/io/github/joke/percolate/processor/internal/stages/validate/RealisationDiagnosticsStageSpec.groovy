package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The text of a method without a plan.
 */
@Tag('unit')
class RealisationDiagnosticsStageSpec extends Specification {

    MapperContext context = Mock()
    @Subject
    RealisationDiagnosticsStage stage = new RealisationDiagnosticsStage(new UnreachedGoals(new PlanWalk()))

    def mapping = method('map', type('T').type, param('a', type('A').type))

    static Refusal refusal(final String text, final boolean fallback = false) {
        Refusal.of(Subjects.none(), text).asFallback(fallback)
    }

    def 'a mapper with an error of its own, or with plans, reports nothing'() {
        def reached = node(source: type('A'))
        reached.settle(land(reached, rule('leaf')))

        when:
        stage.run(context)
        stage.run(context)

        then:
        2 * context.mapperError >>> [true, false]
        1 * context.plans >> [plan(mapping, reached)]
        0 * _
    }

    def 'a root without a source names the parameters'() {
        def subject = plan(mapping, node(), [inputs: inputs(input('a', type('A')), input('b', type('B')))])

        when:
        stage.report(context, subject)

        then:
        1 * context.report(mapping, {
            verifyAll(it) {
                message == ('the source of the return value of map(A) is not declared. Name one of its parameters'
                        + ' (a, b), for example with @Map(source = "a")')
                position != Subjects.none()
            }
        })
        0 * _
    }

    def 'a method without parameters says so'() {
        expect:
        stage.noSource(plan(mapping, node())) == 'the return value of map(A) has no source, because the method has no parameter'
    }

    def 'a declared, structural or sourced root has a source'() {
        expect:
        stage.undeclaredSource(plan(mapping, node(source: type('A')))).empty
        stage.undeclaredSource(plan(mapping, node(), [binding: binding(bound: true)])).empty
        stage.undeclaredSource(plan(mapping, node(), [binding: binding(members: [x: binding()])])).empty
    }

    def 'without any reason the text names the missing conversion and its solution'() {
        def root = node(source: type('A'))
        def missing = node(number: 1, source: type('B'), target: type('C'))
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])

        when:
        stage.report(context, plan(mapping, root))

        then:
        1 * context.methodDirectives >> null
        1 * context.report(mapping, {
            it.message == "map(A): no conversion from B to C for the target 'x'. Add a method such as 'C convert(B source)'"
        })
        0 * _
    }

    def 'the reasons of the nearest goal with one win over fallbacks'() {
        def root = node(source: type('A'))
        def missing = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])
        root.refusals.add(refusal('far fallback', true))
        missing.refusals.addAll([refusal('real'), refusal('real'), refusal('other')])

        when:
        stage.report(context, plan(mapping, root))

        then:
        2 * context.methodDirectives >> null
        1 * context.report(mapping, { it.message == 'map(A): real' })
        1 * context.report(mapping, { it.message == 'map(A): other' })
        0 * _
    }

    def 'a fallback counts only at the place of the closest miss'() {
        def root = node(source: type('A'))
        def missing = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])
        root.refusals.add(refusal('at the root', true))
        missing.refusals.add(refusal('at the miss in map(A)', true))

        when:
        stage.report(context, plan(mapping, root))

        then:
        1 * context.methodDirectives >> null
        1 * context.report(mapping, { it.message == 'at the miss in map(A)' })
        0 * _
    }

    def 'a refusal that is silent at its place is no reason'() {
        def root = node(source: type('A'))
        root.refusals.add(Refusal.at { Optional.empty() })

        expect:
        stage.texts(root, Spot.root('m')) { true } == [:]
        stage.nearest([Map.entry(root, Spot.root('m'))].stream()) { true }.empty
    }
}
