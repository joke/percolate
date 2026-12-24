package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ThisReceiver
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class MapperGraphSpec extends Specification {

    TypeMirror STRING = FakeType.declared('java.lang.String')
    MethodScope scope = new MethodScope(FakeElements.resolved(FakeElements.method('map', STRING)))

    @Subject
    MapperGraph graph = new MapperGraph()

    def 'an empty graph has no operations'() {
        when:
        def operations = new MapperGraph().operations().toList()

        then:
        0 * _

        expect:
        operations.empty
    }

    def 'operations streams exactly the Operation vertices that were landed'() {
        def source = new AddValue(scope, new SourceLocation(AccessPath.of('in')), STRING, Nullability.NON_NULL)
        def target = new AddValue(scope, new TargetLocation(TargetPath.of('out')), STRING, Nullability.NON_NULL)

        when:
        def operation = graph.apply(new AddOperation('build', { CodeBlock.of('x') } as OperationCodegen,
                Weights.STEP, false,
                [new PortBinding(new Port('a', STRING, Nullability.NON_NULL), source)],
                target, Optional.empty(), [] as Set, [], Optional.empty()))
        def operations = graph.operations().toList()

        then:
        0 * _

        expect:
        operations.size() == 1
        operations[0].is(operation)
    }

    def 'a second landing of the same operation over the same sources returns the first one'() {
        when:
        def first = land()
        def again = land()

        then:
        0 * _

        expect:
        again.is(first)
        graph.operations().toList() == [first]
        graph.portSourcesOf(first).count() == 1
    }

    def 'an operation with a different #difference is a different operation'() {
        when:
        def first = land()
        def second = land(change)

        then:
        0 * _

        expect:
        !second.is(first)
        graph.operations().toSet() == [first, second] as Set
        first.seq == 0
        second.seq == 1

        where:
        difference    | change
        'label'       | [label: 'other']
        'weight'      | [weight: 2]
        'port name'   | [port: 'b']
        'source'      | [source: 'other']
        'output'      | [target: 'other']
        'call target' | [callTarget: Optional.of(new MethodCandidate(
                new ResolvedMethod(FakeElements.method('own', FakeType.declared('T')), FakeType.declared('T'), [], []),
                ThisReceiver.INSTANCE))]
    }

    def 'inputsOf are the port sources, and the result of the element mapping'() {
        def plain = land(ports: ['a', 'b'])
        def mapping = land(target: 'other', childScope: Optional.of(
                new ChildScopeDecl(STRING, Nullability.NON_NULL, STRING, Nullability.NON_NULL, false)))
        def fed = graph.portSourcesOf(plain).findFirst().get()

        when:
        def inputs = [plain, mapping].collect { graph.inputsOf(it).toList() }

        then:
        0 * _

        expect:
        inputs == [[fed, fed], [fed, mapping.childScope.get().returnRoot]]
    }

    def 'consumersOf are the operations that a value feeds, each one time'() {
        def twice = land(ports: ['a', 'b'])
        def once = land(target: 'other')
        def fed = graph.portSourcesOf(once).findFirst().get()

        when:
        def consumers = graph.consumersOf(fed).toList()

        then:
        0 * _

        expect:
        consumers.toSet() == [twice, once] as Set
        consumers.size() == 2
    }

    def 'the return root of a child scope is consumed by the operation that owns the scope'() {
        def owner = land(childScope: Optional.of(
                new ChildScopeDecl(STRING, Nullability.NON_NULL, STRING, Nullability.NON_NULL, false)))
        def childRoot = owner.childScope.get().returnRoot
        def element = graph.valueFor(owner.childScope.get(), new ElementLocation(), STRING, Nullability.NON_NULL)

        when:
        def consumers = [childRoot, element, graph.outputOf(owner).get()].collect { graph.consumersOf(it).toList() }
        def owners = [childRoot, element, graph.outputOf(owner).get()].collect { graph.ownerOf(it) }

        then:
        0 * _

        expect:
        consumers == [[owner], [], []]
        owners == [Optional.of(owner), Optional.empty(), Optional.empty()]
    }

    private Operation land(final Map<String, Object> change = [:]) {
        def delta = [label: 'build', weight: 1, port: 'a', source: 'in', target: 'out', callTarget: Optional.empty(),
                     childScope: Optional.empty()] + change
        def source = new AddValue(scope, new SourceLocation(AccessPath.of(delta.source)), STRING, Nullability.NON_NULL)
        def target = new AddValue(scope, new TargetLocation(TargetPath.of(delta.target)), STRING, Nullability.NON_NULL)
        def ports = (delta.ports ?: [delta.port]).collect {
            new PortBinding(new Port(it, STRING, Nullability.NON_NULL), source)
        }
        graph.apply(new AddOperation(delta.label, { CodeBlock.of('x') } as OperationCodegen, delta.weight, false,
                ports, target, delta.childScope, [] as Set, [], delta.callTarget))
    }
}
