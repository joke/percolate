package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Each option that no rule of the plan used.
 */
@Tag('unit')
class ValidateOptionConsumptionStageSpec extends Specification {

    MapperContext context = Mock()
    @Subject
    ValidateOptionConsumptionStage stage = new ValidateOptionConsumptionStage(new PlanWalk())

    DirectiveInput used = DirectiveInput.scalar('zone', 'x', Subjects.none())
    DirectiveInput unused = DirectiveInput.scalar('format', 'y', Subjects.none())

    def root() {
        def child = node(number: 1)
        child.settle(land(child, rule('leaf').withConsumed([used] as Set)))
        def root = node()
        root.settle(land(root, rule('a', 1, Premise.member('x', type('A'))), [child]))
        root
    }

    def 'an unused option of a plan is a permanent error at its subject'() {
        def bindings = binding(options: [used, unused], bound: true)

        def mapping = method('map', null)

        when:
        stage.run(context)

        then:
        1 * context.plans >> [plan(mapping, root(), [binding: bindings])]
        1 * context.report(mapping, Diagnostic.error(
                Subjects.none(),
                "map(): 'format' has no effect on the return value. Remove it")
                .asPermanent())
        0 * _
    }

    def 'a method without a plan is skipped'() {
        when:
        stage.run(context)

        then:
        1 * context.plans >> [plan(method('map', null), node(), [binding: binding(options: [unused], bound: true)])]
        0 * _
    }

    def 'a member is named by its path'() {
        def mapping = method('map', null)

        when:
        stage.report(context, plan(mapping, node()), 'a.b', [unused].stream())

        then:
        1 * context.report(mapping) { it.message == "map(): 'format' has no effect on 'a.b'. Remove it" }
        0 * _
    }

    def 'the used options are those of the chosen rules, and the others are unused'() {
        def plan = plan(method('map', null), root())

        expect:
        stage.used(plan) == [used] as Set
        stage.unused([used, unused], [used] as Set).collect() == [unused]
    }
}
