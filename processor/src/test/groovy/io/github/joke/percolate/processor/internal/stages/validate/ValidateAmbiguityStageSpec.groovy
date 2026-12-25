package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.CostSettler
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule

/**
 * A goal that two rules reach with the same cost.
 */
@Tag('unit')
class ValidateAmbiguityStageSpec extends Specification {

    MapperContext context = Mock()
    @Subject
    ValidateAmbiguityStage stage = new ValidateAmbiguityStage(new CostSettler(), new PlanWalk())

    def 'two cheapest rules are one error that names them in order'() {
        def root = node()
        def first = land(root, rule('second'))
        land(root, rule('first'), [], SecondStrategy)
        root.settle(first)

        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> false
        1 * context.plans >> [plan(method('map', null), root), plan(method('map', null), root)]
        1 * context.report(Diagnostic.error(
                Subjects.none(),
                "ambiguous conversion to Target for the return value in map(): 'first' and 'second' have the same cost."
                        + ' Remove one of them, or add a method that does the whole conversion in one step'))
        0 * _
    }

    def 'a mapper with errors is not checked'() {
        when:
        stage.run(context)

        then:
        1 * context.hasErrors() >> true
        0 * _
    }

    def 'one cheapest rule is no error'() {
        def root = node()
        root.settle(land(root, rule('only')))
        def messages = [] as Set

        when:
        stage.collect(plan(method('map', null), root), messages)

        then:
        0 * _

        expect:
        messages.empty
    }

    def 'equal names state the strategy'() {
        def root = node()
        def one = land(root, rule('same'))
        def other = land(root, rule('same'), [], SecondStrategy)

        expect:
        stage.routes([one, other]) == ["'same' of ${FirstStrategy.name}", "'same' of ${SecondStrategy.name}"]*.toString()
    }

    def 'a call is named by its method'() {
        def called = method('convert', null)
        def landed = land(node(), rule('label').calling(call(called)))

        expect:
        stage.name(landed) == "'null.convert()'"
    }
}
