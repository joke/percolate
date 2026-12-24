package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement

/** {@link ExtractPlanStage} selects the plan of the expanded graph one time, and every later stage reads it. */
@Tag('unit')
class ExtractPlanStageSpec extends Specification {

    MapperContext ctx = new MapperContext(Stub(TypeElement))

    @Subject
    ExtractPlanStage stage = new ExtractPlanStage()

    def 'the plan of the graph is stored in the context'() {
        MapperGraph graph = new MapperGraph()
        def output = new AddValue(new HarnessScope('m()'), new TargetLocation(TargetPath.of('')),
                FakeType.declared('T'), Nullability.NON_NULL)
        def operation = graph.apply(new AddOperation('new T', Stub(Codegen), 1, false, [], output,
                Optional.empty(), [] as Set, [], Optional.empty()))
        def root = graph.outputOf(operation).get()
        graph.markReturnRoot(root)
        ctx.graph = graph

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.plan.chosenProducer(root).get().is(operation)
    }

    def 'a mapper without a graph has no plan'() {
        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.plan == null
    }
}
