package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.TypeUse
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

    static final TypeMirror INTEGER = FakeType.declared('java.lang.Integer')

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

    def 'two uses of a list with a different nullness of the element are two Values, and equal uses are one'() {
        def list = FakeType.declared('java.util.List', STRING)
        def location = new TargetLocation(TargetPath.of('xs'))

        when:
        def present = graph.valueFor(scope, location, TypeUse.nonNull(list, TypeUse.nonNull(STRING)))
        def again = graph.valueFor(scope, location, TypeUse.nonNull(list, TypeUse.nonNull(STRING)))
        def nullable = graph.valueFor(scope, location, TypeUse.nonNull(list, TypeUse.nullable(STRING)))

        then:
        0 * _

        expect:
        present.is(again)
        !present.is(nullable)
    }

    def 'operations streams exactly the Operation vertices that were landed'() {
        def source = new AddValue(scope, new SourceLocation(AccessPath.of('in')), TypeUse.nonNull(STRING))
        def target = new AddValue(scope, new TargetLocation(TargetPath.of('out')), TypeUse.nonNull(STRING))

        when:
        def operation = graph.apply(new AddOperation('build', { CodeBlock.of('x') } as OperationCodegen,
                Weights.STEP, false,
                [new PortBinding(new Port('a', TypeUse.nonNull(STRING)), source)],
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
                new ChildScopeDecl(TypeUse.nonNull(STRING), TypeUse.nonNull(STRING), false)))
        def fed = graph.portSourcesOf(plain).findFirst().get()

        when:
        def inputs = [plain, mapping].collect { graph.inputsOf(it).toList() }

        then:
        0 * _

        expect:
        inputs == [[fed, fed], [fed, graph.elementResultOf(mapping).get()]]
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

    def 'the result for each element is consumed by its operation, but it is not a port source'() {
        def mapping = land(childScope: Optional.of(
                new ChildScopeDecl(TypeUse.nonNull(STRING), TypeUse.nonNull(STRING), false)))
        def result = graph.elementResultOf(mapping).get()
        def element = graph.valueFor(result.scope, new ElementLocation(), TypeUse.nonNull(STRING))

        when:
        def consumers = [result, element, graph.outputOf(mapping).get()].collect { graph.consumersOf(it).toList() }

        then:
        0 * _

        expect:
        consumers == [[mapping], [], []]
        !graph.portSourcesOf(mapping).toList().contains(result)
        result.scope instanceof ChildScope
    }

    def 'an operation that maps no element has no result for one'() {
        def plain = land()

        when:
        def result = graph.elementResultOf(plain)

        then:
        0 * _

        expect:
        result.empty
    }

    def 'two operations on the same element at the same target use one scope'() {
        def map = land(label: 'map', childScope: elements())
        def flatMap = land(label: 'flatMap', childScope: elements(out: INTEGER))
        // the operation of a step is at the same target
        def step = land(label: 'step', step: true, childScope: elements())

        when:
        def results = [map, flatMap, step].collect { graph.elementResultOf(it).get() }

        then:
        0 * _

        expect:
        results[1].scope.is(results[0].scope)
        results[2].is(results[0])
        !results[1].is(results[0])
        graph.consumersOf(results[0]).toSet() == [map, step] as Set
        graph.consumersOf(results[1]).toList() == [flatMap]
    }

    def 'an element with a different #difference has its own scope'() {
        def first = graph.elementResultOf(land(childScope: elements())).get().scope

        when:
        def other = graph.elementResultOf(land([label: 'other'] + change)).get().scope

        then:
        0 * _

        expect:
        !other.is(first)
        other.encode() != first.encode()
        other.parent() == first.parent()

        where:
        difference | change
        'target'   | [target: 'other', childScope: elements()]
        'type'     | [childScope: elements(in: INTEGER)]
        'nullness' | [childScope: elements(inNullness: Nullability.NULLABLE)]
        'binding'  | [childScope: elements(ownerBinding: true)]
    }

    def 'the scope of an element in an element is nested'() {
        def outer = graph.elementResultOf(land(childScope: elements())).get()

        when:
        def inner = graph.elementResultOf(land(scope: outer.scope, target: '', childScope: elements())).get().scope
        def same = graph.elementResultOf(land(label: 'other', scope: outer.scope, target: '', childScope: elements())).get().scope

        then:
        0 * _

        expect:
        same.is(inner)
        inner.parent().get().is(outer.scope)
        !inner.is(outer.scope)
        inner.encode().startsWith(outer.scope.encode())
    }

    def 'null-safe mappings of #what at one target use #count scopes'() {
        def first = land(childScope: elements(ownerBinding: true))
        def second = land([label: 'second', childScope: elements(ownerBinding: true)] + change)

        when:
        def scopes = [first, second].collect { graph.elementResultOf(it).get().scope }.toSet()

        then:
        0 * _

        expect:
        scopes.size() == count

        where:
        what              | change            | count
        'one source'      | [:]               | 1
        'different paths' | [source: 'other'] | 2
    }

    private static Optional<ChildScopeDecl> elements(final Map<String, Object> change = [:]) {
        def string = FakeType.declared('java.lang.String')
        def decl = [in: string, inNullness: Nullability.NON_NULL, out: string, ownerBinding: false] + change
        Optional.of(new ChildScopeDecl(new TypeUse(decl.in, decl.inNullness, []), TypeUse.nonNull(decl.out), decl.ownerBinding))
    }

    private Operation land(final Map<String, Object> change = [:]) {
        def delta = [label: 'build', weight: 1, port: 'a', source: 'in', target: 'out', callTarget: Optional.empty(),
                     childScope: Optional.empty(), scope: scope, step: false] + change
        def location = new TargetLocation(TargetPath.of(delta.target), delta.step)
        def source = new AddValue(delta.scope, new SourceLocation(AccessPath.of(delta.source)), TypeUse.nonNull(STRING))
        def target = new AddValue(delta.scope, location, TypeUse.nonNull(STRING))
        def ports = (delta.ports ?: [delta.port]).collect {
            new PortBinding(new Port(it, TypeUse.nonNull(STRING)), source)
        }
        graph.apply(new AddOperation(delta.label, { CodeBlock.of('x') } as OperationCodegen, delta.weight, false,
                ports, target, delta.childScope, [] as Set, [], delta.callTarget))
    }
}
