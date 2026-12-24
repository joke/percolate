package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl
import io.github.joke.percolate.processor.internal.graph.ElementLocation
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link ValidateMethodCyclesStage} on a real in-memory graph: methods that pass their whole source to each other are
 * one error, and a call that reads a part of its source breaks the cycle.
 */
@Tag('unit')
class ValidateMethodCyclesStageSpec extends Specification {

    TypeMirror type = FakeType.declared('T')
    TypeElement mapperType = Mock()
    MapperGraph graph = new MapperGraph()

    MethodScope first = scopeOf('first')
    MethodScope second = scopeOf('second')
    MethodScope third = scopeOf('third')
    MethodScope fourth = scopeOf('fourth')

    @Subject
    ValidateMethodCyclesStage stage = new ValidateMethodCyclesStage()

    def 'two methods that pass their whole source to each other are one deferrable error that names both'() {
        root(call(first, second, leaf()))
        root(call(second, first, leaf()))

        when:
        def diagnostics = run()

        then:
        0 * _

        expect:
        diagnostics.size() == 1
        verifyAll(diagnostics[0]) {
            position == Subjects.none()
            !permanent
            message == "${first.encode()}, ${second.encode()} call each other without an end, because no call reads" +
                    ' a part of its source. Likely missing: a conversion method for the element types'
        }
    }

    def 'two methods that call each other on the elements of #what: #errors errors, also if two operations use one element scope'() {
        def step = new TargetLocation(TargetPath.of('')).asStep()
        operation(first, port(), leaf(), part())
        def inner = mapping(first, source == 'part' ? part() : leaf(), step)
        def outer = root(mapping(first, step))
        def element = graph.elementResultOf(outer).get().scope
        call(element, second, new ElementLocation())
        root(call(second, first, leaf()))

        when:
        def diagnostics = run()

        then:
        0 * _

        expect:
        graph.elementResultOf(inner).get().scope.is(element)
        diagnostics.size() == errors

        where:
        what                 | source  | errors
        'the whole source'   | 'whole' | 1
        'a part of a source' | 'part'  | 0
    }

    def 'two separate cycles are two errors'() {
        root(call(first, second, leaf()))
        root(call(second, first, leaf()))
        root(call(third, fourth, leaf()))
        root(call(fourth, third, leaf()))

        when:
        def diagnostics = run()

        then:
        0 * _

        expect:
        diagnostics.size() == 2
    }

    def 'a call in one direction is no cycle'() {
        root(call(first, second, leaf()))
        root(operation(second, port(), leaf()))

        when:
        def diagnostics = run()

        then:
        0 * _

        expect:
        diagnostics.empty
    }

    def 'a call on an accessor result breaks the cycle'() {
        root(call(first, second, leaf()))
        operation(second, port(), leaf(), part())
        root(call(second, first, part()))

        when:
        def diagnostics = run()

        then:
        0 * _

        expect:
        diagnostics.empty
    }

    def 'nothing is reported for a mapper that already has an error'() {
        root(call(first, second, leaf()))
        root(call(second, first, leaf()))
        def ctx = context()
        def earlier = Diagnostic.error(Subjects.none(), 'earlier')
        ctx.report(earlier)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics == [earlier]
    }

    def 'nothing is reported without a plan'() {
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'endlessCalls ignores a call that lost against a cheaper plan'() {
        def winner = root(operation(first, port(), leaf()))
        call(first, second, leaf())
        root(operation(second, port(), leaf()))

        when:
        def calls = stage.endlessCalls(graph, ExtractedPlan.extract(graph))

        then:
        0 * _

        expect:
        winner.callTarget.empty
        calls.vertexSet() == [first, second] as Set
        calls.edgeSet().empty
    }

    def 'endlessCalls ignores a call of a method that is not generated'() {
        root(call(first, second, leaf()))

        when:
        def calls = stage.endlessCalls(graph, ExtractedPlan.extract(graph))

        then:
        0 * _

        expect:
        calls.vertexSet() == [first] as Set
        calls.edgeSet().empty
    }

    def 'endlessCalls attributes a call in an element scope to the method that owns it'() {
        def owner = root(mapping(first, leaf()))
        call(graph.elementResultOf(owner).get().scope, second, new ElementLocation())
        root(operation(second, port(), leaf()))

        when:
        def calls = stage.endlessCalls(graph, ExtractedPlan.extract(graph))

        then:
        0 * _

        expect:
        calls.containsEdge(first, second)
    }

    def 'methodScope climbs nested element scopes to the method'() {
        def outer = mapping(first, leaf())
        def inner = mapping(graph.elementResultOf(outer).get().scope, new ElementLocation())

        when:
        def scope = stage.methodScope(graph.elementResultOf(inner).get().scope)

        then:
        0 * _

        expect:
        scope == first
    }

    def 'calledMethod is empty for an operation that calls no method'() {
        def candidate = operation(first, port(), leaf())

        when:
        def called = stage.calledMethod(candidate)

        then:
        0 * _

        expect:
        called.empty
    }

    def 'calledMethod is empty for a call on a receiver that is not the mapper'() {
        Receiver other = Mock()
        def candidate = operation(first, port(), leaf(), root(), new MethodCandidate(second.method, other))

        when:
        def called = stage.calledMethod(candidate)

        then:
        0 * _

        expect:
        called.empty
    }

    def 'readsPart follows a rebuilt value to its accessor'() {
        operation(first, port(), leaf(), part())
        operation(first, port(), part(), intermediate())
        def candidate = root(call(first, second, intermediate()))

        when:
        def reads = stage.readsPart(graph, ExtractedPlan.extract(graph), candidate)

        then:
        0 * _

        expect:
        reads
    }

    def 'readsPart is false for a value that is rebuilt from the whole parameter'() {
        operation(first, port(), leaf(), intermediate())
        def candidate = root(call(first, second, intermediate()))

        when:
        def reads = stage.readsPart(graph, ExtractedPlan.extract(graph), candidate)

        then:
        0 * _

        expect:
        !reads
    }

    def 'readsPart does not count a value that enters through #description'() {
        operation(first, port(), leaf(), part())
        def candidate = root(operation(first, entry, part()))

        when:
        def reads = stage.readsPart(graph, ExtractedPlan.extract(graph), candidate)

        then:
        0 * _

        expect:
        !reads

        where:
        description         | entry
        'an ambient port'   | Port.byName('context', FakeType.declared('T'), Nullability.NON_NULL, 'context')
        'a sub-target port' | Port.subTarget('child', FakeType.declared('T'), Nullability.NON_NULL)
    }

    def 'an element is a part of the source when its owner reads an accessor'() {
        operation(first, port(), leaf(), part())
        def owner = root(mapping(first, part()))
        def candidate = call(graph.elementResultOf(owner).get().scope, second, new ElementLocation())

        when:
        def reads = stage.readsPart(graph, ExtractedPlan.extract(graph), candidate)

        then:
        0 * _

        expect:
        reads
    }

    private List<Diagnostic> run() {
        def ctx = context()
        stage.run(ctx)
        ctx.diagnostics
    }

    private MapperContext context() {
        def ctx = new MapperContext(mapperType)
        ctx.plan = ExtractedPlan.extract(graph)
        ctx
    }

    private MethodScope scopeOf(final String name) {
        new MethodScope(FakeElements.resolved(FakeElements.method(name, type, FakeElements.param('source', type))))
    }

    private Operation root(final Operation operation) {
        graph.markReturnRoot(graph.outputOf(operation).get())
        operation
    }

    private Operation call(final Scope caller, final MethodScope callee, final Location argument) {
        operation(caller, port(), argument, root(), new MethodCandidate(callee.method, ThisReceiver.INSTANCE))
    }

    private Operation operation(
            final Scope scope, final Port port, final Location source, final Location output = root(),
            final MethodCandidate callTarget = null) {
        graph.apply(new AddOperation('op', codegen(), callTarget ? 2 : 1, false,
                [new PortBinding(port, value(scope, source))], value(scope, output), Optional.empty(), [] as Set, [],
                Optional.ofNullable(callTarget)))
    }

    private Operation mapping(final Scope scope, final Location source, final Location output = root()) {
        def child = new ChildScopeDecl(type, Nullability.NON_NULL, type, Nullability.NON_NULL, false)
        graph.apply(new AddOperation('map', codegen(), 1, false, [new PortBinding(port(), value(scope, source))],
                value(scope, output), Optional.of(child), [] as Set, [], Optional.empty()))
    }

    private OperationCodegen codegen() {
        { -> CodeBlock.of('x') } as OperationCodegen
    }

    private AddValue value(final Scope scope, final Location location) {
        new AddValue(scope, location, type, Nullability.NON_NULL)
    }

    private Port port() {
        Port.byTypeOrDecline('value', type, Nullability.NON_NULL)
    }

    private Location leaf() {
        new SourceLocation(AccessPath.of('source'))
    }

    private Location part() {
        new SourceLocation(new AccessPath(['source', 'part']))
    }

    private Location root() {
        new TargetLocation(TargetPath.of(''))
    }

    private Location intermediate() {
        new TargetLocation(TargetPath.of('intermediate'))
    }
}
