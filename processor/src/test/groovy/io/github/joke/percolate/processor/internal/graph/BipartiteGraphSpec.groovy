package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import org.jgrapht.Graph
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * Unit-tested over plain opaque {@link TypeMirror} tokens: {@link MapperGraph} never queries a type beyond its
 * {@code toString()} key component, so a {@link FakeType} declared-type token (identity-equal, pure {@code toString()})
 * stands in for the compiler's mirror without any mock traffic.
 */
@Tag('unit')
class BipartiteGraphSpec extends Specification {

    TypeMirror STRING = FakeType.declared('java.lang.String')
    TypeMirror INT = FakeType.declared('int')
    TypeMirror INTEGER = FakeType.declared('java.lang.Integer')
    TypeMirror LONG = FakeType.declared('long')
    TypeMirror LIST_OF_INT = FakeType.declared('java.util.List', INTEGER)
    TypeMirror LIST_OF_STRING = FakeType.declared('java.util.List', STRING)

    final MapperGraph graph = new MapperGraph()
    final Scope scope = new HarnessScope('m()')

    // ---- Value identity and dedup (design D4) ---------------------------------------------------

    def 'type-identical demands at one location dedup to a single shared Value'() {
        final var loc = new SourceLocation(AccessPath.of('street'))

        when:
        final var first = graph.valueFor(scope, loc, STRING, Nullability.NON_NULL)
        final var second = graph.valueFor(scope, loc, STRING, Nullability.NON_NULL)

        then:
        0 * _

        expect:
        first.is(second)
    }

    def 'type-divergent demands at one location are distinct Values'() {
        final var loc = new SourceLocation(AccessPath.of('number'))

        when:
        final var first = graph.valueFor(scope, loc, INT, Nullability.NON_NULL)
        final var second = graph.valueFor(scope, loc, LONG, Nullability.NON_NULL)

        then:
        0 * _

        expect:
        !first.is(second)
    }

    def 'nullness-divergent demands at one location are distinct Values'() {
        final var loc = new SourceLocation(AccessPath.of('name'))

        when:
        final var first = graph.valueFor(scope, loc, STRING, Nullability.NON_NULL)
        final var second = graph.valueFor(scope, loc, STRING, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        !first.is(second)
    }

    def 'a Value has the type and the nullness of its creation'() {
        when:
        final var value = graph.valueFor(
                scope, new SourceLocation(AccessPath.of('x')), STRING, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        value.type.is(STRING)
        value.nullness == Nullability.NULLABLE
    }

    // ---- Ids ------------------------------------------------------------------------------------

    def 'id() encodes a Value with its scope, location, type and nullness'() {
        final var value = new Value(
                new SourceLocation(AccessPath.of('x')), scope, STRING, Nullability.NON_NULL)

        when:
        final var id = value.id()

        then:
        0 * _

        expect:
        id == scope.encode() + '::src[x]::java.lang.String::NON_NULL'
    }

    def 'the id of a value, an operation, a child scope and a method scope is built one time'() {
        final var method = new MethodScope(FakeElements.resolved(FakeElements.method('map', STRING)))
        final var decl = new ChildScopeDecl(INTEGER, Nullability.NON_NULL, STRING, Nullability.NON_NULL, false)
        final var op = graph.apply(new AddOperation('map', Stub(Codegen), 1, false, [port('src', LIST_OF_INT)],
                target('out', LIST_OF_STRING), Optional.of(decl), [] as Set, [], Optional.empty()))
        final var value = graph.outputOf(op).get()
        final var child = graph.elementResultOf(op).get().scope

        when:
        final var first = [value.id(), op.id(), child.encode(), method.encode()]
        final var second = [value.id(), op.id(), child.encode(), method.encode()]

        then:
        0 * _

        expect:
        [first, second].transpose().every { a, b -> a.is(b) }
    }

    // ---- Atomic AddOperation (design D1, D3) ----------------------------------------------------

    def 'AddOperation lands the Operation with one output edge and one inbound edge per port'() {
        final var op = graph.apply(constructor('addr', [port('number', INT), port('street', STRING)]))

        when:
        final var view = graph.bipartiteView()
        final var outgoing = view.outgoingEdgesOf(op).size()
        final var incoming = view.incomingEdgesOf(op)

        then:
        0 * _

        expect:
        outgoing == 1
        incoming.size() == 2
        incoming.collect { it.portId.get() }.toSet() == ['number', 'street'].toSet()
    }

    def 'a landed Operation carries the spec label and exposes no strategy FQN'() {
        final var op = graph.apply(constructor('addr', [port('street', STRING)]))

        when:
        final var label = op.label
        final var fieldNames = Operation.declaredFields*.name

        then:
        0 * _

        expect:
        label == 'new addr'
        !fieldNames.contains('strategyFqn')
    }

    def 'a zero-port Operation lands with an output edge and no inbound edges'() {
        final var op = graph.apply(constructor('FLAG', []))

        when:
        final var view = graph.bipartiteView()
        final var outgoing = view.outgoingEdgesOf(op).size()
        final var incoming = view.incomingEdgesOf(op)

        then:
        0 * _

        expect:
        outgoing == 1
        incoming.empty
    }

    def 'one Value feeding two ports yields two distinct port-labelled edges'() {
        final var x = leaf('x', INT)
        final var op = graph.apply(new AddOperation('new Range', Stub(Codegen), 1, false,
                [new PortBinding(new Port('low', INT, Nullability.NON_NULL), x),
                 new PortBinding(new Port('high', INT, Nullability.NON_NULL), x)],
                target('range', STRING), Optional.empty(), [] as Set, [], Optional.empty()))

        when:
        final var view = graph.bipartiteView()
        final var inbound = view.incomingEdgesOf(op)
        final var sources = inbound.collect { view.getEdgeSource(it) }.toSet()

        then:
        0 * _

        expect:
        inbound.size() == 2
        inbound.collect { it.portId.get() }.toSet() == ['low', 'high'].toSet()
        sources.size() == 1
    }

    // ---- Shared-Value overloads (design D1, D4) ------------------------------------------------

    def 'overloaded constructors share a type-identical street Value but split on a divergent number'() {
        final var c1 = graph.apply(new AddOperation('C1', Stub(Codegen), 1, false,
                [port('number', INT), port('street', STRING)],
                target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))
        final var c2 = graph.apply(new AddOperation('C2', Stub(Codegen), 2, false,
                [port('number', LONG), port('street', STRING)],
                target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))

        when:
        final var view = graph.bipartiteView()
        final var streetShared = sourceOfPort(view, c1, 'street').is(sourceOfPort(view, c2, 'street'))
        final var numberDistinct = !sourceOfPort(view, c1, 'number').is(sourceOfPort(view, c2, 'number'))
        final var outputShared = outputOf(view, c1).is(outputOf(view, c2))

        then:
        0 * _

        // the equal-typed street port is one shared Value, the divergent number ports are distinct;
        // both Operations produce the one shared output Value (an OR over its producers)
        expect:
        streetShared
        numberDistinct
        outputShared
    }

    // ---- Scope invariant (design D2 of change share-element-scopes) --------------------------------------------

    def 'an element edge goes from a scope to an operation in its direct parent'() {
        final var op = graph.apply(constructor('out', []))
        final var element = elementOf(scope)

        when:
        graph.addDep(element, op, Dep.element())

        then:
        0 * _

        expect:
        graph.elementResultOf(op).get().is(element)
    }

    def '#what is rejected, because it crosses a scope boundary'() {
        final var op = graph.apply(constructor('out', []))
        final var nested = graph.apply(new AddOperation('nested', Stub(Codegen), 1, false, [],
                new AddValue(childOf(scope), new TargetLocation(TargetPath.of('')), STRING, Nullability.NON_NULL),
                Optional.empty(), [] as Set, [], Optional.empty()))
        final var vertices = [
                operation: op, output: graph.outputOf(op).get(), nestedOperation: nested,
                element  : elementOf(scope), deeper: elementOf(childOf(scope)), sameLevel: graph.apply(leaf('p', STRING))]

        when:
        graph.addDep(vertices[from], vertices[to], dep)

        then:
        final var error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message.contains(vertices[from].id())

        where:
        what                                     | from              | to                | dep
        'a port edge out of a child scope'       | 'element'         | 'operation'       | Dep.port('p')
        'an output edge out of a child scope'    | 'nestedOperation' | 'output'          | Dep.output()
        'an element edge into a child scope'     | 'sameLevel'       | 'nestedOperation' | Dep.element()
        'an element edge that skips a level'     | 'deeper'          | 'operation'       | Dep.element()
        'an element edge in one scope'           | 'sameLevel'       | 'operation'       | Dep.element()
        'an element edge to a value'             | 'element'         | 'output'          | Dep.element()
        'an element edge from an operation'      | 'nestedOperation' | 'operation'       | Dep.element()
    }

    def 'an element mapping mints the result for each element eagerly and declares its element input lazily'() {
        final var decl = new ChildScopeDecl(
                INTEGER, Nullability.NON_NULL, STRING, Nullability.NON_NULL, false)
        final var op = graph.apply(new AddOperation('map', Stub(Codegen), 1, false,
                [port('src', LIST_OF_INT)],
                target('out', LIST_OF_STRING), Optional.of(decl), [] as Set, [], Optional.empty()))
        final var result = graph.elementResultOf(op).get()
        final var child = result.scope

        when:
        final var elementType = child.elementInput.type
        final var elementNullness = child.elementInput.nullness
        final var elementAtLocation = child.elementInput.location instanceof ElementLocation
        final var noElementRoot = graph.scopeView(child).vertexSet() == [result] as Set

        then:
        0 * _

        // the return-root Value is minted eagerly inside the child scope; the element input is declared
        // (type INTEGER at an ElementLocation), not minted as a Value; no element param-root Value exists
        // until a port reuses it
        expect:
        result.type == STRING
        child.parent().get().is(scope)
        elementType == INTEGER
        elementNullness == Nullability.NON_NULL
        elementAtLocation
        noElementRoot
    }

    def 'the view of a scope is live and contains no other scope and no element edge'() {
        final var decl = new ChildScopeDecl(INTEGER, Nullability.NON_NULL, STRING, Nullability.NON_NULL, false)
        final var parentView = graph.scopeView(scope)

        when:
        final var before = parentView.vertexSet().size()
        final var op = graph.apply(new AddOperation('map', Stub(Codegen), 1, false,
                [port('src', LIST_OF_INT)],
                target('out', LIST_OF_STRING), Optional.of(decl), [] as Set, [], Optional.empty()))
        final var result = graph.elementResultOf(op).get()
        final var childView = graph.scopeView(result.scope)

        then:
        0 * _

        expect:
        before == 0
        parentView.vertexSet() == [graph.portSourcesOf(op).findFirst().get(), op, graph.outputOf(op).get()] as Set
        parentView.edgeSet().size() == 2
        !parentView.edgeSet().any { it.elementEdge }
        childView.vertexSet() == [result] as Set
        childView.edgeSet().empty
        graph.bipartiteView().edgeSet().count { it.elementEdge } == 1
    }

    def 'the view of a scope is read-only'() {
        final var value = graph.valueFor(scope, new SourceLocation(AccessPath.of('a')), STRING, Nullability.NON_NULL)

        when:
        graph.scopeView(scope).removeVertex(value)

        then:
        thrown(UnsupportedOperationException)
        0 * _
    }

    // ---- Return-root lookup (relocated from BuildMethodBodies.returnRoot, decompose-engine-stages) --------------

    def 'returnRootIn finds the seeded return-root Value owned by the given scope'() {
        final var loc = new TargetLocation(TargetPath.of(''))
        final var root = graph.valueFor(scope, loc, STRING, Nullability.NON_NULL)
        graph.markReturnRoot(root)

        when:
        final var found = graph.returnRootIn(scope)

        then:
        0 * _

        expect:
        found.is(root)
    }

    def 'returnRootIn fails fast when the scope seeded no return-root'() {
        when:
        graph.returnRootIn(scope)

        then:
        thrown(IllegalStateException)
        0 * _
    }

    // ---- Vertex / edge identity ----------------------------------------------------------------

    def 'a Dep edge is equal only to itself'() {
        final var dep = Dep.port('p')

        when:
        final var self = dep == dep
        final var samePortDiffers = dep != Dep.port('p')
        final var outputDiffers = dep != Dep.output()

        then:
        0 * _

        expect:
        self
        samePortDiffers
        outputDiffers
    }

    def 'an Operation vertex is equal only to itself'() {
        final var first = graph.apply(constructor('a', [port('x', STRING)]))
        final var second = graph.apply(constructor('b', [port('y', STRING)]))

        when:
        final var self = first == first
        final var other = first != second

        then:
        0 * _

        expect:
        self
        other
    }

    def 'the result of a null-safe mapping is at the declared target, on an element for the #what source'() {
        final var decl = new ChildScopeDecl(
                INTEGER, Nullability.NON_NULL, STRING, Nullability.NON_NULL, true)
        final var source = new AddValue(scope, new SourceLocation(new AccessPath(path)), INTEGER, Nullability.NULLABLE)
        // the result is declared, also if the operation makes a step
        final var step = new TargetLocation(TargetPath.of('out')).asStep()

        when:
        final var op = graph.apply(new AddOperation('nullSafe', Stub(Codegen), 1, false,
                [new PortBinding(new Port('source', INTEGER, Nullability.NULLABLE), source)],
                new AddValue(scope, step, STRING, Nullability.NON_NULL), Optional.of(decl), [] as Set, [], Optional.empty()))
        final var result = graph.elementResultOf(op).get()
        final var child = result.scope

        then:
        0 * _

        expect:
        result.loc == new TargetLocation(TargetPath.of('out'))
        child.elementInput.location == new ElementLocation(name)
        child.elementInput.name == name
        child.nullSafeSource.get().is(source)

        where:
        what        | path       | name
        'parameter' | ['u']      | 'u'
        'deeper'    | ['u', 'a'] | '<element>'
    }

    // ---- helpers --------------------------------------------------------------------------------

    private static GraphVertex sourceOfPort(final Graph<GraphVertex, Dep> view, final Operation op, final String portName) {
        view.incomingEdgesOf(op).find { it.portId.get() == portName }.with { dep -> view.getEdgeSource(dep) }
    }

    private static GraphVertex outputOf(final Graph<GraphVertex, Dep> view, final Operation op) {
        view.getEdgeTarget(view.outgoingEdgesOf(op).first())
    }

    private Value elementOf(final Scope parent) {
        graph.valueFor(childOf(parent), new TargetLocation(TargetPath.of('')), STRING, Nullability.NON_NULL)
    }

    private Scope childOf(final Scope parentScope) {
        final var element = new InputDecl(new ElementLocation(), STRING, Nullability.NON_NULL, 'element', Visibility.LOCAL)
        new ChildScope(parentScope, TargetPath.of(''), element, Optional.empty())
    }

    private AddValue leaf(final String slot, final TypeMirror type) {
        new AddValue(scope, new SourceLocation(AccessPath.of(slot)), type, Nullability.NON_NULL)
    }

    private AddValue target(final String slot, final TypeMirror type) {
        new AddValue(scope, new TargetLocation(TargetPath.of(slot)), type, Nullability.NON_NULL)
    }

    private PortBinding port(final String name, final TypeMirror type) {
        new PortBinding(new Port(name, type, Nullability.NON_NULL), leaf(name, type))
    }

    private AddOperation constructor(final String outputSlot, final List<PortBinding> ports) {
        new AddOperation('new ' + outputSlot, Stub(Codegen), 1, false, ports,
                target(outputSlot, STRING), Optional.empty(), [] as Set, [], Optional.empty())
    }
}
