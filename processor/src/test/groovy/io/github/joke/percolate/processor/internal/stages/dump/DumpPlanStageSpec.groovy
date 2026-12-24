package io.github.joke.percolate.processor.internal.stages.dump

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

@Tag('unit')
class DumpPlanStageSpec extends Specification {

    TypeMirror STRING = Mock()
    MapperGraph graph = new MapperGraph()
    Scope scope = new HarnessScope('m()')

    GraphDumpWriter writer = Mock()
    @Subject
    DumpPlanStage stage = new DumpPlanStage(writer)

    def ctx = new MapperContext(Stub(TypeElement))

    def 'a mapper with no plan is skipped entirely'() {
        when:
        stage.run(ctx)

        then:
        0 * _
    }

    def 'the chosen producer and its target value are in-plan; an unproduced value is not'() {
        def param = graph.valueFor(scope, new SourceLocation(AccessPath.of('p')), STRING, Nullability.NON_NULL)
        def root = graph.valueFor(scope, new TargetLocation(TargetPath.of('')), STRING, Nullability.NON_NULL)
        graph.markReturnRoot(root)
        def op = graph.apply(new AddOperation('new Thing', Stub(Codegen), 1, false,
                [new PortBinding(new Port('p', STRING, Nullability.NON_NULL),
                        new AddValue(scope, new SourceLocation(AccessPath.of('p')), STRING, Nullability.NON_NULL))],
                new AddValue(scope, new TargetLocation(TargetPath.of('')), STRING, Nullability.NON_NULL),
                Optional.empty(), [] as Set, [], Optional.empty()))
        def orphan = graph.valueFor(scope, new TargetLocation(TargetPath.of('orphan')), STRING, Nullability.NON_NULL)
        ctx.plan = ExtractedPlan.extract(graph)

        when:
        stage.run(ctx)

        then:
        1 * writer.dumpWithRefusals(ctx, 'plan', { predicate ->
            verifyAll(predicate) {
                test(root)
                test(op)
                !test(orphan)
                !test(param)
            }
        }, false)
        0 * _
    }

    def 'the stage itself asks the plan nothing, so a mapper without debug output pays nothing'() {
        ctx.plan = Mock(ExtractedPlan)

        when:
        stage.run(ctx)

        then:
        1 * writer.dumpWithRefusals(ctx, 'plan', { it }, false)
        0 * _
    }
}
