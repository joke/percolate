package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.processor.internal.graph.MethodInputs
import io.github.joke.percolate.processor.model.MethodTree
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.spi.conversion.Place
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.Supplier

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * All warnings of a mapper: of the check of the names, and of the rules that the plans use.
 */
@Tag('unit')
class ReportWarningsStageSpec extends Specification {

    MapperContext context = Mock()
    SpotSubjects subjects = Mock()
    io.github.joke.percolate.spi.Subject position = Mock()
    ExtensionGuard guard = Mock()

    @Subject
    ReportWarningsStage stage = new ReportWarningsStage(new PlanWalk(), subjects, guard)

    def mapping = method('map', null)

    static Rule warned(final Rule rule, final String... texts) {
        texts.inject(rule) { found, text -> found.warning { Place place -> "${place.description()} $text".toString() } }
    }

    def 'a step that is used gives its warning at the place of the step'() {
        def root = node()
        root.settle(land(root, warned(rule('leaf'), 'is odd')))

        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        1 * context.trees >> []
        1 * context.plans >> [plan(mapping, root)]
        1 * guard.guard(context, { it.method.is(mapping) }) { it instanceof Supplier } >> { args -> Optional.of(args[2].get()) }
        1 * subjects.of(context, { it.root.is(root) }, Spot.root('map()')) >> position
        1 * context.report(Diagnostic.warning(position, 'the return value in map() is odd'))
        0 * _
    }

    def 'a step that is not selected gives no warning'() {
        def root = node()
        def selected = land(root, rule('selected'))
        land(root, warned(rule('other'), 'is odd'))
        root.settle(selected)

        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        1 * context.trees >> []
        1 * context.plans >> [plan(mapping, root)]
        1 * guard.guard(context, { it.method.is(mapping) }) { it instanceof Supplier } >> { args -> Optional.of(args[2].get()) }
        0 * _
    }

    def 'a step in a body gives its warning at the place of the body'() {
        def content = node(number: 1)
        content.settle(land(content, warned(rule('leaf'), 'is odd')))
        def root = node()
        root.settle(land(root, rule('each', 1, Premise.each(type('A'), type('B'))), [content]))

        expect:
        stage.warnings(plan(mapping, root)).keySet() == ['an element of the return value in map() is odd'] as Set
    }

    def 'two equal warnings at one place are reported one time'() {
        def root = node()
        root.settle(land(root, warned(rule('leaf'), 'is odd', 'is odd')))

        when:
        stage.report(context, plan(mapping, root))

        then:
        1 * subjects.of(context, { it.root.is(root) }, Spot.root('map()')) >> position
        1 * context.report(Diagnostic.warning(position, 'the return value in map() is odd'))
        0 * _
    }

    def 'a text that does not name the method gets its name'() {
        expect:
        stage.named(plan(mapping, node()), text) == expected

        where:
        text           | expected
        'odd'          | 'map(): odd'
        'odd in map()' | 'odd in map()'
    }

    def 'the warnings of the check of the names are reported as they are'() {
        def warning = Diagnostic.warning(position, 'map(): nothing reads it')
        def tree = new MethodTree(new ResolvedMethod(mapping, type('T').type, [], []), Binding.NONE,
                new MethodInputs([]), [warning])

        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        1 * context.trees >> [tree]
        1 * context.plans >> []
        1 * context.report(warning)
        0 * _
    }

    def 'a mapper with an error is not generated and has no warnings'() {
        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> true
        0 * _
    }

    def 'a method without a plan has no warnings'() {
        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        1 * context.trees >> []
        1 * context.plans >> [plan(mapping, node())]
        0 * _
    }
}
