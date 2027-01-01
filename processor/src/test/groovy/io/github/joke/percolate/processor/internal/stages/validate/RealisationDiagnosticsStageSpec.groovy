package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import java.util.function.Supplier

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The errors of a method without a plan.
 */
@Tag('unit')
class RealisationDiagnosticsStageSpec extends Specification {

    MapperContext context = Mock()
    UnreachedGoals unreached = Mock()
    GapChain chains = Mock()
    FailureBuilder failures = Mock()
    FailureRenderer renderer = Mock()
    SpotSubjects subjects = Mock()
    ExtensionGuard guard = Mock()

    @Subject
    RealisationDiagnosticsStage stage =
            new RealisationDiagnosticsStage(unreached, chains, failures, renderer, subjects, guard)

    def mapping = method('map', type('T').type, param('a', type('A').type))

    def 'a mapper with an error of its own reports nothing'() {
        when:
        stage.run(context)

        then:
        1 * context.mapperError >> true
        0 * _
    }

    def 'only the plans without a result are reported'() {
        def reached = node(source: type('A'))
        reached.settle(land(reached, rule('leaf')))
        def open = plan(mapping, node(source: type('A')))
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached, chains, failures, renderer, subjects, guard])

        when:
        spied.run(context)

        then:
        1 * context.mapperError >> false
        1 * context.plans >> [plan(mapping, reached), open]
        1 * guard.guard(context, { it.is(open.method) }) { it instanceof Supplier } >> { args -> Optional.of(args[2].get()) }
        1 * spied.reported(context, open) >> { callRealMethod() }
        1 * spied.report(context, open) >> {}
        1 * spied._
        0 * _
    }

    def 'a root without a source names the parameters'() {
        def subject = plan(mapping, node(), [inputs: inputs(input('a', type('A')), input('b', type('B')))])

        when:
        def report = stage.undeclaredSource(subject).get()

        then:
        0 * _

        expect:
        verifyAll(report) {
            code == FailureCode.NO_SOURCE
            headline == 'the source of the return value of map(A) is not declared. Name one of its parameters (a, b),' +
                    ' for example with @Map(source = "a")'
            position != Subjects.none()
            declarations == [position]
        }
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
        stage.undeclaredSource(plan(mapping, node(), [binding: binding()
                .withBranches([DirectiveInput.structured('b', [:], Subjects.none())])])).empty
    }

    def 'a return value is declared by a binding, by its parts and by branches'() {
        expect:
        stage.isDeclared(value) == expected

        where:
        value                                                                          | expected
        binding()                                                                      | false
        binding(path: ['a'], bound: true)                                              | true
        binding(members: [a: binding()])                                               | true
        binding().withBranches([DirectiveInput.structured('b', [:], Subjects.none())]) | true
    }

    def 'each chain is one report'() {
        def subject = plan(mapping, node(source: type('A')))
        def chain = new GapChain.Chain([], 0)
        def report = FailureReport.builder().headline('h').build()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached, chains, failures, renderer, subjects, guard])

        when:
        spied.explain(context, subject)

        then:
        1 * spied.nullResult(context, subject, Spot.root(subject.signature())) >> Optional.empty()
        1 * chains.of(subject.root, Spot.root(subject.signature())) >> [chain]
        1 * failures.build(context, subject, chain) >> report
        1 * spied.report(context, subject, report) >> {}
        1 * spied._
        0 * _
    }

    def 'a null result is reported instead of the reasons of the goals'() {
        def subject = plan(mapping, node())
        def report = FailureReport.builder().headline('h').build()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached, chains, failures, renderer, subjects, guard])

        when:
        spied.explain(context, subject)

        then:
        1 * spied.nullResult(context, subject, Spot.root(subject.signature())) >> Optional.of(report)
        1 * spied.report(context, subject, report) >> {}
        1 * spied._
        0 * _
    }

    def 'the first goal by its place with a null result of a named method is reported'() {
        def root = Spot.root('map(A)')
        def late = new Spot('map', [], ['z'], ['z'], false)
        def early = new Spot('map', [], ['a'], ['a'], false)
        def plain = node(source: type('A'))
        def rest = node(number: 1, source: nullable('R'))
        def subject = plan(mapping, plain)
        def report = FailureReport.builder().headline('h').build()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached, chains, failures, renderer, subjects, guard])

        when:
        def found = spied.nullResult(context, subject, root)

        then:
        1 * unreached.below(plain, root) >> [(plain): late, (rest): early]
        1 * spied.isNullResult(plain.goal) >> true
        1 * spied.isNullResult(rest.goal) >> true
        1 * spied.nullResult(context, subject, rest, early) >> report
        1 * spied._
        0 * _

        expect:
        found == Optional.of(report)
    }

    def 'the report of a null result stands at the declaration of the target'() {
        def goal = node()
        goal = node(source: nullable('R'))
        def subject = plan(mapping, goal)
        def spot = new Spot('map', [], ['v'], ['v'], false)
        io.github.joke.percolate.spi.Subject place = Mock()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached, chains, failures, renderer, subjects, guard])

        when:
        def report = spied.nullResult(context, subject, goal, spot)

        then:
        1 * subjects.of(context, subject, spot) >> place
        1 * spied.nullResultText(goal.goal, spot) >> 'why'
        1 * spied._
        0 * _

        expect:
        verifyAll(report) {
            code == FailureCode.USING_NULL
            headline == 'why'
            position.is(place)
            corrections == ['Name a method whose result is not @Nullable, or let the target accept null']
        }
    }

    def 'a null result of a named method is a problem only where no null can stand: #name, #source, #target'() {
        def goal = key(source: source, target: target).toBuilder().returnedBy(Optional.ofNullable(name)).build()

        expect:
        stage.isNullResult(goal) == expected

        where:
        name   | source        | target        | expected
        'conv' | nullable('R') | type('T')     | true
        null   | nullable('R') | type('T')     | false
        'conv' | type('R')     | type('T')     | false
        'conv' | null          | type('T')     | false
        'conv' | nullable('R') | nullable('T') | false
    }

    def 'the text of a null result names the method and the target'() {
        def goal = key().toBuilder().returnedBy(Optional.of('conv')).build()

        expect:
        stage.nullResultText(goal, new Spot('map', [], ['v'], ['v'], false)) ==
                'using = "conv": the method can return null, and the target \'v\' does not accept null here'
    }

    def 'a report is rendered and recorded for its method'() {
        TypeElement mapper = Mock()
        def subject = plan(mapping, node())
        def report = FailureReport.builder().headline('h').build()
        def diagnostic = Diagnostic.error(Subjects.none(), 'text')

        when:
        stage.report(context, subject, report)

        then:
        1 * context.mapperType >> mapper
        1 * renderer.render(report, mapper) >> diagnostic
        1 * context.report(mapping, diagnostic)
        0 * _
    }
}
