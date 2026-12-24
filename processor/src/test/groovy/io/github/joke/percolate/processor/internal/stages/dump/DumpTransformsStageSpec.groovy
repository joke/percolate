package io.github.joke.percolate.processor.internal.stages.dump

import io.github.joke.percolate.spi.TypeUse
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
import io.github.joke.percolate.spi.Port
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

@Tag('unit')
class DumpTransformsStageSpec extends Specification {

    TypeMirror STRING = Mock()
    MapperGraph graph = new MapperGraph()
    Scope scope = new HarnessScope('m()')

    GraphDumpWriter writer = Mock()
    @Subject
    DumpTransformsStage stage = new DumpTransformsStage(writer)

    def ctx = new MapperContext(Stub(TypeElement))

    def 'a mapper with no plan is skipped entirely'() {
        when:
        stage.run(ctx)

        then:
        0 * _
    }

    def 'reachable vertices pass the transforms predicate; an orphan does not'() {
        def param = graph.valueFor(scope, new SourceLocation(AccessPath.of('p')), TypeUse.nonNull(STRING))
        def root = graph.valueFor(scope, new TargetLocation(TargetPath.of('')), TypeUse.nonNull(STRING))
        graph.markReturnRoot(root)
        graph.apply(new AddOperation('new Thing', Stub(Codegen), 1, false,
                [new PortBinding(new Port('p', TypeUse.nonNull(STRING)),
                        new AddValue(scope, new SourceLocation(AccessPath.of('p')), TypeUse.nonNull(STRING)))],
                new AddValue(scope, new TargetLocation(TargetPath.of('')), TypeUse.nonNull(STRING)),
                Optional.empty(), [] as Set, [], Optional.empty()))
        def orphan = graph.valueFor(scope, new TargetLocation(TargetPath.of('orphan')), TypeUse.nonNull(STRING))
        ctx.plan = ExtractedPlan.extract(graph)

        when:
        stage.run(ctx)

        then:
        1 * writer.dump(ctx, 'transforms') { predicate ->
            verifyAll(predicate) {
                test(root)
                test(param)
                !test(orphan)
            }
        }
        0 * _
    }

    def 'the stage itself asks the plan nothing, so a mapper without debug output pays nothing'() {
        ctx.plan = Mock(ExtractedPlan)

        when:
        stage.run(ctx)

        then:
        1 * writer.dump(ctx, 'transforms') { it }
        0 * _
    }
}
