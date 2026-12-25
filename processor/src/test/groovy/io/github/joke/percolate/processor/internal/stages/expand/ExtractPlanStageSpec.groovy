package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.CostSettler
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.node

/**
 * The cheapest rules of a mapper, selected one time.
 */
@Tag('unit')
class ExtractPlanStageSpec extends Specification {

    CostSettler settler = Mock()
    MapperContext context = Mock()
    @Subject
    ExtractPlanStage stage = new ExtractPlanStage(settler)

    def 'the goals of the mapper are settled'() {
        def goals = [node()]

        when:
        stage.run(context)

        then:
        1 * context.goals >> goals
        1 * settler.settle(goals)
        0 * _
    }
}
