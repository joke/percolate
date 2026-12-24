package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.DirectiveInput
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
 * {@link ValidateOptionConsumptionStage} seam, unit-tested directly: computes {@code declared − consumed} for every
 * target path a reader attached inputs to, against the operations of the graph's <strong>winning</strong> plan
 * (least-cost, {@link io.github.joke.percolate.processor.internal.graph.ExtractedPlan}), reporting a permanent
 * diagnostic (design D14) for any declared {@link DirectiveInput} no operation in that plan stamped as consumed.
 */
@Tag('unit')
class ValidateOptionConsumptionStageSpec extends Specification {

    TypeMirror STRING = FakeType.declared('java.lang.String')
    TypeMirror INTEGER = FakeType.declared('java.lang.Integer')
    TypeElement mapperType = Mock()

    @Subject
    ValidateOptionConsumptionStage stage = new ValidateOptionConsumptionStage()

    ResolvedMethod method = FakeElements.resolved(FakeElements.method('map', STRING))
    MethodScope scope = new MethodScope(method)

    def 'a zone declared on a winning plan that stamped no options is diagnosed as having no effect'() {
        def graph = new MapperGraph()
        landOp(graph, 'assign', Weights.STEP, [] as Set)
        def ctx = context(graph, '', zoneInput())

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        with(ctx.diagnostics[0]) {
            permanent
            message.contains("'zone' has no effect")
        }
    }

    def 'an option without an effect at the target path "#path" names #place'() {
        def graph = new MapperGraph()
        landOp(graph, 'assign', Weights.STEP, [] as Set)
        def ctx = context(graph, path, zoneInput())

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == messages

        where:
        path                    | place              | messages
        ''                      | 'the return value' | ["'zone' has no effect on the return value: no production in the winning plan consumed it"]
        'born'                  | 'the target'       | ["'zone' has no effect on 'born': no production in the winning plan consumed it"]
        "born.${Port.ARGUMENT}" | 'nothing'          | []
    }

    def 'a zone consumed by the winning plan raises no diagnostic'() {
        def graph = new MapperGraph()
        def zone = zoneInput()
        landOp(graph, 'bridge', Weights.STEP, [zone] as Set)
        def ctx = context(graph, '', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a format consumed by the winning plan raises no diagnostic'() {
        def graph = new MapperGraph()
        def format = formatInput()
        landOp(graph, 'format', Weights.STEP, [format] as Set)
        def ctx = context(graph, '', format)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a path with no attached inputs is never diagnosed'() {
        def graph = new MapperGraph()
        landOp(graph, 'assign', Weights.STEP, [] as Set)
        def ctx = new MapperContext(mapperType)
        ctx.plan = ExtractedPlan.extract(graph)
        ctx.methodDirectives = [new MethodDirectives(method, [], [:], [], [:])]

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'an input attached at a path with no bind (e.g. a method-level @MapEnum table) is never checked'() {
        // no operation consumes the zone, so a bound path's zone would ordinarily be flagged
        def graph = new MapperGraph()
        landOp(graph, 'assign', Weights.STEP, [] as Set)
        def ctx = new MapperContext(mapperType)
        ctx.plan = ExtractedPlan.extract(graph)
        ctx.methodDirectives = [new MethodDirectives(method, [], ['': [zoneInput()]], [], [:])]

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'an option consumed only by a losing (non-winning) candidate is still diagnosed'() {
        def graph = new MapperGraph()
        def output = new AddValue(scope, root(), STRING, Nullability.NON_NULL)
        def zone = zoneInput()
        // cheap winner: consumes nothing
        def cheap = graph.apply(new AddOperation('cheap', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [], output, Optional.empty(), [] as Set, [], Optional.empty()))
        // expensive loser: would have consumed zone, but costs more so never wins
        graph.apply(new AddOperation('expensive', { CodeBlock.of('x') } as OperationCodegen,
                Weights.STEP * 100, false, [], output, Optional.empty(), [zone] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(cheap).get())
        def ctx = context(graph, '', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        ctx.diagnostics[0].message.contains("'zone' has no effect")
    }

    def 'a zone consumed anywhere along a multi-hop winning plan raises no diagnostic'() {
        def graph = new MapperGraph()
        def zone = zoneInput()
        def bridgeOutput = new AddValue(scope, root(), STRING, Nullability.NON_NULL)
        def spokeInput = new AddValue(scope, source('in'), STRING, Nullability.NON_NULL)
        def bridge = graph.apply(new AddOperation('bridge', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(new Port('x', STRING, Nullability.NON_NULL), spokeInput)],
                bridgeOutput, Optional.empty(), [zone] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(bridge).get())
        def ctx = context(graph, '', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a value shared by two ports in the winning plan is visited once, still contributing its consumed keys'() {
        def graph = new MapperGraph()
        def zone = zoneInput()
        def midOut = new AddValue(scope, new TargetLocation(new TargetPath(['mid'])), STRING, Nullability.NON_NULL)
        graph.apply(new AddOperation('mid', { CodeBlock.of('m') } as OperationCodegen, Weights.STEP,
                false, [], midOut, Optional.empty(), [zone] as Set, [], Optional.empty()))
        def rootOp = graph.apply(new AddOperation('assemble', { CodeBlock.of('r') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(new Port('a', STRING, Nullability.NON_NULL), midOut),
                        new PortBinding(new Port('b', STRING, Nullability.NON_NULL), midOut)],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(rootOp).get())
        def ctx = context(graph, '', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a nested target path that resolves to a port is checked against that port\'s producer, not the root'() {
        def graph = new MapperGraph()
        def zone = zoneInput()
        def child = new AddValue(scope, new TargetLocation(new TargetPath(['x'])), STRING, Nullability.NON_NULL)
        graph.apply(new AddOperation('child', { CodeBlock.of('c') } as OperationCodegen, Weights.STEP,
                false, [], child, Optional.empty(), [zone] as Set, [], Optional.empty()))
        def rootOp = graph.apply(new AddOperation('build', { CodeBlock.of('build') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(Port.subTarget('x', STRING, Nullability.NON_NULL), child)],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(rootOp).get())
        def ctx = context(graph, 'x', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a declared option whose nested target path names no port is diagnosed (nothing could have consumed it)'() {
        def graph = new MapperGraph()
        // root's assembly op declares only port "y" — a directive naming target "x" cannot be resolved
        def child = new AddValue(scope, new TargetLocation(new TargetPath(['y'])), STRING, Nullability.NON_NULL)
        graph.apply(new AddOperation('child', { CodeBlock.of('c') } as OperationCodegen, Weights.STEP,
                false, [], child, Optional.empty(), [] as Set, [], Optional.empty()))
        def op = graph.apply(new AddOperation('build', { CodeBlock.of('build') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(Port.subTarget('y', STRING, Nullability.NON_NULL), child)],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(op).get())
        def ctx = context(graph, 'x', zoneInput())

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        ctx.diagnostics[0].message.contains("'zone' has no effect")
    }

    def 'checkPath is a no-op when no inputs are declared at the path'() {
        def ctx = new MapperContext(mapperType)
        def scope = new MethodScope(FakeElements.resolved(FakeElements.method('map', STRING)))
        ExtractedPlan plan = Mock()

        when:
        stage.checkPath('address', [], scope, new MapperGraph(), plan, ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'nothing is checked for a method without a plan, because a different stage reports it'() {
        def graph = new MapperGraph()
        graph.markReturnRoot(graph.apply(new AddValue(scope, root(), STRING, Nullability.NON_NULL)))
        def ctx = context(graph, '', zoneInput())

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'an option of a member is found inside a child with the binding of its owner'() {
        def graph = new MapperGraph()
        def zone = zoneInput()
        def leaf = new AddValue(scope, source('in'), STRING, Nullability.NULLABLE)
        def child = new ChildScopeDecl(STRING, Nullability.NON_NULL, STRING, Nullability.NON_NULL, true)
        def owner = graph.apply(new AddOperation('nullSafe', { CodeBlock.of('x') } as OperationCodegen, Weights.STEP,
                false, [new PortBinding(new Port('source', STRING, Nullability.NULLABLE), leaf)],
                new AddValue(scope, root(), STRING, Nullability.NULLABLE), Optional.of(child), [] as Set, [],
                Optional.empty()))
        def inner = graph.elementResultOf(owner).get()
        def member = new AddValue(inner.scope, new TargetLocation(new TargetPath(['x'])), STRING, Nullability.NON_NULL)
        graph.apply(new AddOperation('format', { CodeBlock.of('c') } as OperationCodegen, Weights.STEP, false, [],
                member, Optional.empty(), [zone] as Set, [], Optional.empty()))
        graph.apply(new AddOperation('build', { CodeBlock.of('b') } as OperationCodegen, Weights.STEP, false,
                [new PortBinding(Port.subTarget('x', STRING, Nullability.NON_NULL), member)],
                new AddValue(inner.scope, inner.loc, STRING, Nullability.NON_NULL), Optional.empty(), [] as Set, [],
                Optional.empty()))
        graph.markReturnRoot(graph.outputOf(owner).get())
        def ctx = context(graph, 'x', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'nothing is checked when the context has no method directives'() {
        def graph = new MapperGraph()
        landOp(graph, 'assign', Weights.STEP, [] as Set)
        def ctx = new MapperContext(mapperType)
        ctx.plan = ExtractedPlan.extract(graph)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'an option that only a rejected assembly uses for the same target is diagnosed'() {
        def graph = new MapperGraph()
        def zone = zoneInput()
        def out = new AddValue(scope, root(), STRING, Nullability.NON_NULL)
        // the rejected assembly lands first, so a search that ignores the plan would find it
        land(graph, 'rejected', 5, [subTarget('x', INTEGER)], out)
        def chosen = land(graph, 'chosen', 1, [subTarget('x', STRING)], out)
        land(graph, 'uses the zone', 1, [], member('x', INTEGER), [zone])
        land(graph, 'ignores the zone', 1, [], member('x', STRING))
        graph.markReturnRoot(graph.outputOf(chosen).get())
        def ctx = context(graph, 'x', zone)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics*.message == ["'zone' has no effect on 'x': no production in the winning plan consumed it"]
    }

    def 'targetValue is the value that the plan uses for the member "#path"'() {
        def graph = new MapperGraph()
        def out = new AddValue(scope, root(), STRING, Nullability.NON_NULL)
        // the plan converts the assembled value to the return value, and the port of the conversion is no member
        def converted = new AddValue(scope, root(), INTEGER, Nullability.NON_NULL)
        def convert = land(graph, 'convert', 1, [new PortBinding(new Port('in', INTEGER, Nullability.NON_NULL), converted)], out)
        land(graph, 'build', 1, [subTarget('x', STRING)], converted)
        land(graph, 'x', 1, [], member('x', STRING))
        graph.markReturnRoot(graph.outputOf(convert).get())

        when:
        def target = stage.targetValue(graph, ExtractedPlan.extract(graph), scope, path)

        then:
        0 * _

        expect:
        target.map { it.loc.segment() + it.type } == Optional.ofNullable(expected)

        where:
        path   | expected
        ''     | 'tgt[]java.lang.String'
        'x'    | 'tgt[x]java.lang.String'
        'in'   | null
        'x.in' | null
    }

    def 'an input at a different target is not the same target'() {
        def graph = new MapperGraph()
        def target = graph.apply(member('x', STRING))
        def others = [member('y', STRING), new AddValue(new HarnessScope('other'), target.loc, STRING, Nullability.NON_NULL)]

        when:
        def same = others.collect { stage.isSameTarget(target, graph.apply(it)) }

        then:
        0 * _

        expect:
        same == [false, false]
        stage.isSameTarget(target, graph.apply(member('x', INTEGER)))
    }

    def 'nothing is checked when the context has no plan'() {
        def ctx = new MapperContext(mapperType)
        ctx.methodDirectives = [new MethodDirectives(method, [], ['': [zoneInput()]], [], [:])]

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    private void landOp(final MapperGraph graph, final String label, final int weight, final Set<DirectiveInput> consumed) {
        def op = graph.apply(new AddOperation(label, { CodeBlock.of('x') } as OperationCodegen, weight, false, [],
                new AddValue(scope, root(), STRING, Nullability.NON_NULL), Optional.empty(), consumed, [], Optional.empty()))
        graph.markReturnRoot(graph.outputOf(op).get())
    }

    private Operation land(final MapperGraph graph, final String label, final int weight, final List<PortBinding> ports,
            final AddValue output, final List<DirectiveInput> consumed = []) {
        graph.apply(new AddOperation(label, { CodeBlock.of('x') } as OperationCodegen, weight, false, ports, output,
                Optional.empty(), consumed as Set, [], Optional.empty()))
    }

    private AddValue member(final String name, final TypeMirror type) {
        new AddValue(scope, new TargetLocation(new TargetPath([name])), type, Nullability.NON_NULL)
    }

    private PortBinding subTarget(final String name, final TypeMirror type) {
        new PortBinding(Port.subTarget(name, type, Nullability.NON_NULL), member(name, type))
    }

    private DirectiveInput zoneInput(final String zone = 'Europe/Berlin') {
        DirectiveInput.scalar('zone', zone, Subjects.none())
    }

    private DirectiveInput formatInput(final String pattern = 'yyyy-MM-dd') {
        DirectiveInput.scalar('format', pattern, Subjects.none())
    }

    private TargetLocation root() {
        new TargetLocation(new TargetPath([]))
    }

    private SourceLocation source(final String segment) {
        new SourceLocation(new AccessPath([segment]))
    }

    private MapperContext context(final MapperGraph graph, final String targetPath, final DirectiveInput input) {
        def ctx = new MapperContext(mapperType)
        ctx.plan = ExtractedPlan.extract(graph)
        def bind = new Bind(targetPath.empty ? [] : targetPath.split('\\.').toList(), [], Subjects.none())
        ctx.methodDirectives = [new MethodDirectives(method, [bind], [(targetPath): [input]], [], [:])]
        ctx
    }
}
