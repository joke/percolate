package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Refusal
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link RealisationDiagnosticsStage} seam, unit-tested directly: each unreachable return-root {@code Value} (infinite
 * extraction cost over a constructed {@link MapperGraph}) is recorded on the context as a transient "no plan"
 * {@link Diagnostic} (design D14) naming the deepest unreachable demand and its type. Nothing is recorded when the
 * graph is absent or the mapper already carries an error (a targeted diagnostic already explains it).
 *
 * <p>Unit-tested over {@link FakeType} and {@link FakeElements}, the javac-free stand-ins: this stage never reaches a
 * {@code ResolveCtx} and only ever prints {@code type.toString()} in its message.
 */
@Tag('unit')
class RealisationDiagnosticsStageSpec extends Specification {

    TypeMirror STRING = FakeType.declared('java.lang.String')
    TypeMirror LIST_OF_STRING = FakeType.declared('java.util.List', STRING)

    ResolvedMethod method = FakeElements.resolved(FakeElements.method('map', STRING))
    MethodScope scope = new MethodScope(method)
    TypeElement mapperType = Mock()
    @Subject
    RealisationDiagnosticsStage stage = new RealisationDiagnosticsStage()

    def 'an unreachable return root is recorded as a transient no-plan diagnostic naming the missing producer and type'() {
        def graph = new MapperGraph()
        def root = graph.apply(new AddValue(scope, root(), STRING, Nullability.NON_NULL))
        graph.markReturnRoot(root)
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        with(ctx.diagnostics[0]) {
            !permanent
            message.contains('no plan for tgt[]')
            message.contains('java.lang.String')
        }
    }

    def 'the deepest unreachable demand is descended to and named, not the return root itself'() {
        def graph = new MapperGraph()
        def child = new AddValue(scope, new TargetLocation(new TargetPath(['x'])), STRING, Nullability.NON_NULL)
        def operation = graph.apply(new AddOperation('build', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(new Port('x', STRING, Nullability.NON_NULL), child)],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(operation).get())
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        // the message blames the unreachable child demand tgt[x], not the root
        expect:
        ctx.diagnostics.size() == 1
        ctx.diagnostics[0].message.contains('tgt[x] has no producer')
    }

    def 'nothing is recorded when the mapper already carries an error'() {
        def graph = new MapperGraph()
        graph.markReturnRoot(graph.apply(new AddValue(scope, root(), STRING, Nullability.NON_NULL)))
        def ctx = context(graph)
        ctx.report(Diagnostic.error(Subjects.none(), 'already scarred').asPermanent())

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
    }

    def 'nothing is recorded when there is no graph'() {
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a reachable return root records no diagnostic'() {
        // a root produced by a nullary (portless) operation — finite cost, so reachable
        def graph = new MapperGraph()
        def operation = graph.apply(new AddOperation('supply', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [], new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(operation).get())
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'an unreachable root whose producers refused it reports each distinct refusal once'() {
        def graph = new MapperGraph()
        def returnValue = graph.apply(new AddValue(scope, root(), STRING, Nullability.NON_NULL))
        returnValue.addInadmissible(new Refusal(Subjects.none(), 'no accessor for this type'))
        returnValue.addInadmissible(new Refusal(Subjects.none(), 'no accessor for this type'))
        graph.markReturnRoot(returnValue)
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == ['no accessor for this type']
    }

    def 'the refusal that is nearest to the return value wins over the refusal of the miss'() {
        def graph = new MapperGraph()
        def intermediate = new AddValue(scope, root(), LIST_OF_STRING, Nullability.NON_NULL)
        demandOver(graph, intermediate).addInadmissible(new Refusal(Subjects.none(), 'demand'))
        graph.apply(intermediate).addInadmissible(new Refusal(Subjects.none(), 'miss'))
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == ['demand']
    }

    def 'a refusal wins over a fallback that is nearer to the return value'() {
        def graph = new MapperGraph()
        def intermediate = new AddValue(scope, root(), LIST_OF_STRING, Nullability.NON_NULL)
        demandOver(graph, intermediate).addInadmissible(new Refusal(Subjects.none(), 'demand', true))
        graph.apply(intermediate).addInadmissible(new Refusal(Subjects.none(), 'miss'))
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == ['miss']
    }

    def 'a miss without a refusal reports the fallback of the demand that it is an intermediate of'() {
        def graph = new MapperGraph()
        def returnValue = demandOver(graph, new AddValue(scope, root(), LIST_OF_STRING, Nullability.NON_NULL))
        returnValue.addInadmissible(new Refusal(Subjects.none(), 'no conversion of the element', true))
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == ['no conversion of the element']
    }

    def 'a fallback of the return value does not explain a member without a producer'() {
        def graph = new MapperGraph()
        def member = new AddValue(scope, new TargetLocation(new TargetPath(['x'])), STRING, Nullability.NON_NULL)
        demandOver(graph, member).addInadmissible(new Refusal(Subjects.none(), 'no conversion', true))
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        ctx.diagnostics[0].message.contains('tgt[x] has no producer')
    }

    def 'the refusal of an element explains the container without a plan'() {
        def graph = new MapperGraph()
        def childScope = new ChildScopeDecl(STRING, Nullability.NON_NULL, STRING, Nullability.NON_NULL, false)
        def operation = graph.apply(new AddOperation('map', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [], new AddValue(scope, root(), LIST_OF_STRING, Nullability.NON_NULL),
                Optional.of(childScope), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(operation).get())
        graph.elementResultOf(operation).get().addInadmissible(new Refusal(Subjects.none(), 'element'))
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == ['element']
    }

    def 'the deepest miss on a source-path demand is labelled by its node id, not a target path'() {
        // a producer whose reachable leaf port is skipped for the unreachable multi-segment ACCESS port
        def graph = new MapperGraph()
        def leaf = new AddValue(scope, new SourceLocation(new AccessPath(['in'])), STRING,
                Nullability.NON_NULL)
        def access = new AddValue(scope, new SourceLocation(new AccessPath(['in', 'missing'])), STRING,
                Nullability.NON_NULL)
        def operation = graph.apply(new AddOperation('build', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false,
                [new PortBinding(new Port('a', STRING, Nullability.NON_NULL), leaf),
                 new PortBinding(new Port('b', STRING, Nullability.NON_NULL), access)],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(operation).get())
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        // the message blames the ACCESS demand by node id, not a tgt[...] label
        expect:
        ctx.diagnostics[0].message.contains('src[in.missing]')
    }

    def 'an operation unreachable only through its child scope blames the root demand itself'() {
        // a scope-owning operation with no unsatisfied port — its child return-root is what is unreachable
        def graph = new MapperGraph()
        def childScope = new ChildScopeDecl(STRING, Nullability.NON_NULL, STRING,
                Nullability.NON_NULL, false)
        def operation = graph.apply(new AddOperation('map', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [], new AddValue(scope, root(), LIST_OF_STRING, Nullability.NON_NULL),
                Optional.of(childScope), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(operation).get())
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics[0].message.contains('no plan for tgt[]')
    }

    def 'a producer cycle among unreachable demands terminates and reports the revisited demand'() {
        // root <- opA(port p -> child); child <- opB(port q -> root): a 2-cycle, both unreachable
        def graph = new MapperGraph()
        def rootAdd = new AddValue(scope, root(), STRING, Nullability.NON_NULL)
        def childAdd = new AddValue(scope, new TargetLocation(new TargetPath(['b'])), STRING,
                Nullability.NON_NULL)
        def opA = graph.apply(new AddOperation('a', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP, false,
                [new PortBinding(new Port('p', STRING, Nullability.NON_NULL), childAdd)], rootAdd,
                Optional.empty(), [] as Set, [], Optional.empty()))
        graph.apply(new AddOperation('b', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP, false,
                [new PortBinding(new Port('q', STRING, Nullability.NON_NULL), rootAdd)], childAdd,
                Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(opA).get())
        def ctx = context(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        ctx.diagnostics[0].message.contains('tgt[] has no producer')
    }

    private static TargetLocation root() {
        new TargetLocation(new TargetPath([]))
    }

    // The return root of the graph, produced only from the given source, which has no producer.
    private Value demandOver(final MapperGraph graph, final AddValue source) {
        def operation = graph.apply(new AddOperation('build', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(new Port('x', source.type, Nullability.NON_NULL), source)],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.outputOf(operation).get().tap { graph.markReturnRoot(it) }
    }

    private MapperContext context(final MapperGraph graph) {
        def ctx = new MapperContext(mapperType)
        ctx.plan = ExtractedPlan.extract(graph)
        ctx
    }
}
