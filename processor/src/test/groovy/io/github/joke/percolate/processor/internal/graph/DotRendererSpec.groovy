package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Subjects
import org.jgrapht.graph.DirectedMultigraph
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * Unit-tested over the {@link FakeType} declared and primitive tokens: {@link DotRenderer} structurally inspects a raw
 * {@link TypeMirror} ({@code getKind()}, {@code instanceof DeclaredType}, {@code asElement().getSimpleName()}), which a
 * {@link FakeType} answers without any mock traffic.
 */
@Tag('unit')
class DotRendererSpec extends Specification {

    TypeMirror STRING = FakeType.declared('String')
    TypeMirror INT = FakeType.marker(TypeKind.INT)

    final MapperGraph graph = new MapperGraph()
    final Scope scope = new HarnessScope('m()')
    final DotRenderer renderer = new DotRenderer()

    def 'renders Operations as boxes, Values as ellipses, and labels edges by port'() {
        graph.apply(new AddOperation('new Address', Stub(Codegen), 1, false,
                [port('number', INT), port('street', STRING)],
                target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))

        when:
        def dot = renderer.render(graph.bipartiteView(), scope.encode()) { false }

        then:
        0 * _

        // the Operation is a box carrying its typed label; Values are ellipses; ports label the edges
        expect:
        dot.contains('shape="box"')
        dot.contains('shape="ellipse"')
        dot.contains('new Address (1)')
        dot.contains('label="number"')
        dot.contains('label="street"')
        dot.contains(scope.encode())
        !dot.contains('$$Lambda')
    }

    def 'value types render simple names with a JSpecify nullness mark, no package qualifiers'() {
        // a non-null String target and a nullable String source
        graph.apply(new AddOperation('assign', Stub(Codegen), 0, false,
                [new PortBinding(new Port('value', TypeUse.nullable(STRING)),
                        new AddValue(scope, new SourceLocation(AccessPath.of('s')), TypeUse.nullable(STRING)))],
                target('name', STRING), Optional.empty(), [] as Set, [], Optional.empty()))

        when:
        def dot = renderer.render(graph.bipartiteView(), scope.encode()) { false }

        then:
        0 * _

        // the non-null target reads String! and the nullable source reads String?, never the FQN in the label
        expect:
        dot.contains('String!')
        dot.contains('String?')
        !dot.contains('java.lang.String!')
        !dot.contains('java.lang.String?')
    }

    def 'unreachable vertices are dimmed (grey, dashed) while reachable ones are not'() {
        graph.apply(new AddOperation('new Address', Stub(Codegen), 1, false,
                [port('street', STRING)], target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))

        // every Operation is marked unreachable
        when:
        def dot = renderer.render(graph.bipartiteView(), scope.encode()) { it instanceof Operation }

        then:
        0 * _

        // the dimmed Operation box is grey and dashed; the un-dimmed Value keeps its fill
        expect:
        dot.contains('style="filled,dashed"')
        dot.contains('fillcolor="#DDDDDD"')
        dot.contains('#D7F0D0')
    }

    def 'the text does not depend on the insertion order of the vertices and the edges'() {
        def operation = graph.apply(new AddOperation('new Range', Stub(Codegen), 1, false,
                [port('low', INT), port('high', INT)], target('range', STRING), Optional.empty(), [] as Set, [],
                Optional.empty()))
        def shared = [port('b', INT), port('a', INT)].collect { new PortBinding(it.port, port('low', INT).source) }
        graph.apply(new AddOperation('pair', Stub(Codegen), 1, false, shared, target('range', STRING),
                Optional.empty(), [] as Set, [], Optional.empty()))
        graph.outputOf(operation).get().addInadmissible(new Refusal(Subjects.none(), 'reason'))
        graph.portSourcesOf(operation).findFirst().get().addInadmissible(new Refusal(Subjects.none(), 'other'))
        def view = graph.bipartiteView()
        def reversed = new DirectedMultigraph<GraphVertex, Dep>(Dep)
        view.vertexSet().toList().reverse().each { reversed.addVertex(it) }
        view.edgeSet().toList().reverse().each { reversed.addEdge(view.getEdgeSource(it), view.getEdgeTarget(it), it) }

        when:
        def texts = [view, reversed].collect { renderer.render(it, scope.encode(), { false }, true) }

        then:
        0 * _

        expect:
        view.vertexSet().toList() != reversed.vertexSet().toList()
        texts[0] == texts[1]
    }

    def 'the vertices are in the order of their ids'() {
        def values = ['c', 'a', 'b'].collect { name ->
            graph.valueFor(scope, new SourceLocation(AccessPath.of(name)), TypeUse.nonNull(STRING))
        }

        when:
        def vertices = renderer.vertices(graph.bipartiteView())

        then:
        0 * _

        expect:
        vertices == [values[1], values[2], values[0]]
    }

    def 'the edges are in the order of their source, their target and their port'() {
        def source = port('s', INT).source
        def ports = ['b', 'a'].collect { new PortBinding(new Port(it, TypeUse.nonNull(INT)), source) }
        def operations = ['first', 'second'].collect {
            graph.apply(new AddOperation(it, Stub(Codegen), 1, false, ports, target('t', STRING),
                    Optional.empty(), [] as Set, [], Optional.empty()))
        }
        def input = graph.portSourcesOf(operations[0]).findFirst().get().id()
        def output = graph.outputOf(operations[0]).get().id()
        def view = graph.bipartiteView()

        when:
        def edges = renderer.edges(view)

        then:
        0 * _

        expect:
        edges.collect { [view.getEdgeSource(it).id(), view.getEdgeTarget(it).id(), it.portId.orElse('')] } == [
                [operations[0].id(), output, ''],
                [operations[1].id(), output, ''],
                [input, operations[0].id(), 'a'],
                [input, operations[0].id(), 'b'],
                [input, operations[1].id(), 'a'],
                [input, operations[1].id(), 'b'],
        ]
    }

    def 'appendStatement: renders a bracketed attribute list when attrs are non-empty'() {
        def dot = new StringBuilder()

        when:
        renderer.appendStatement(dot, 'a -> b', [label: 'x', shape: 'box'])

        then:
        0 * _

        expect:
        dot.toString() == '  a -> b [label="x", shape="box"];\n'
    }

    def 'appendStatement: omits the bracket entirely when attrs are empty'() {
        def dot = new StringBuilder()

        when:
        renderer.appendStatement(dot, 'a -> b', [:])

        then:
        0 * _

        expect:
        dot.toString() == '  a -> b;\n'
    }

    def 'edgeAttributes: a labelled port carries a label attribute'() {
        when:
        def attributes = renderer.edgeAttributes(Dep.port('street'))

        then:
        0 * _

        expect:
        attributes == [label: 'street']
    }

    def 'edgeAttributes: an output edge with no port id carries no attributes'() {
        when:
        def attributes = renderer.edgeAttributes(Dep.output())

        then:
        0 * _

        expect:
        attributes == [:]
    }

    def 'quote: escapes an embedded quote after doubling a literal backslash'() {
        when:
        def quoted = renderer.quote('a\\b"c')

        then:
        0 * _

        expect:
        quoted == '"a\\\\b\\"c"'
    }

    def 'valueLabel: combines the location segment with the formatted type'() {
        def value = new Value(new SourceLocation(AccessPath.of('addr')), scope, TypeUse.nonNull(STRING))

        when:
        def label = renderer.valueLabel(value)

        then:
        0 * _

        expect:
        label == new SourceLocation(AccessPath.of('addr')).segment() + '\\nString!'
    }

    def 'formatType: a non-declared kind (e.g. a primitive) renders unmarked regardless of nullness'() {
        when:
        def formatted = renderer.formatType(INT, Nullability.NON_NULL)

        then:
        0 * _

        expect:
        formatted == 'int'
    }

    def 'formatType: a declared type carries its top-level nullness mark'() {
        when:
        def formatted = renderer.formatType(STRING, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        formatted == 'String?'
    }

    def 'body: a non-declared type falls back to its raw toString'() {
        when:
        def body = renderer.body(INT)

        then:
        0 * _

        expect:
        body == 'int'
    }

    def 'body: a declared type with type arguments renders simple-name generics, with no nested nullness mark'() {
        def list = FakeType.declared('Map', FakeType.declared('String'), FakeType.declared('Integer'))

        when:
        def body = renderer.body(list)

        then:
        0 * _

        expect:
        body == 'Map<String, Integer>'
    }

    def 'topMark: NULLABLE renders ?, NON_NULL renders !'() {
        when:
        def marks = [renderer.topMark(Nullability.NULLABLE), renderer.topMark(Nullability.NON_NULL)]

        then:
        0 * _

        expect:
        marks == ['?', '!']
    }

    def 'fillColor: each location kind renders its own fill, with a fallback for anything else'() {
        when:
        def fills = [
                renderer.fillColor(valueAt(new SourceLocation(AccessPath.of('s')))),
                renderer.fillColor(valueAt(new TargetLocation(TargetPath.of('t')))),
                renderer.fillColor(valueAt(new ElementLocation())),
                renderer.fillColor(valueAt(new ConstantLocation('k'))),
        ]

        then:
        0 * _

        expect:
        fills == ['#CFE8FF', '#D7F0D0', '#FFE0B3', 'white']
    }

    def 'vertexAttributes: an Operation is a filled grey box labelled with its weight'() {
        def operation = graph.apply(new AddOperation('new Address', Stub(Codegen), 3, false,
                [port('street', STRING)], target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))

        when:
        def attributes = renderer.vertexAttributes(operation, false)

        then:
        0 * _

        expect:
        attributes == [
                label    : 'new Address (3)',
                shape    : 'box',
                style    : 'filled',
                fillcolor: '#EEEEEE',
        ]
    }

    def 'vertexAttributes: dimming overrides style and fill for both Operations and Values'() {
        def operation = graph.apply(new AddOperation('new Address', Stub(Codegen), 3, false,
                [port('street', STRING)], target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))
        def value = valueAt(new SourceLocation(AccessPath.of('s')))

        when:
        def operationAttributes = renderer.vertexAttributes(operation, true)
        def valueAttributes = renderer.vertexAttributes(value, true)

        then:
        0 * _

        expect:
        operationAttributes.style == 'filled,dashed'
        operationAttributes.fillcolor == '#DDDDDD'
        valueAttributes.style == 'filled,dashed'
        valueAttributes.fillcolor == '#DDDDDD'
    }

    def 'refusals render as note-shaped negative space beside their Value, in recorded order'() {
        def value = valueAt(new TargetLocation(TargetPath.of('label')))
        value.addInadmissible(new Refusal(Subjects.none(), 'first reason'))
        value.addInadmissible(new Refusal(Subjects.none(), 'second reason'))
        def dot = new StringBuilder()

        when:
        renderer.appendRefusals(dot, value)

        then:
        0 * _

        expect:
        dot.toString().indexOf('first reason') < dot.toString().indexOf('second reason')
        dot.toString().contains('shape="note"')
        dot.toString().contains('fillcolor="#FFD6D6"')
        !dot.toString().contains('shape="box"')
    }

    def 'a refusal draws a dashed edge into the Value it was recorded against, carrying no port label'() {
        def value = valueAt(new TargetLocation(TargetPath.of('label')))
        value.addInadmissible(new Refusal(Subjects.none(), 'no producer here'))
        def dot = new StringBuilder()

        when:
        renderer.appendRefusals(dot, value)

        then:
        0 * _

        expect:
        dot.toString().contains(renderer.quote(value.id() + '#refused-0') + ' -> ' + renderer.quote(value.id()))
        dot.toString().contains('style="dashed"')
    }

    def 'an Operation vertex contributes no refusal node'() {
        def operation = graph.apply(new AddOperation('new Address', Stub(Codegen), 1, false,
                [port('street', STRING)], target('addr', STRING), Optional.empty(), [] as Set, [], Optional.empty()))
        def dot = new StringBuilder()

        when:
        renderer.appendRefusals(dot, operation)

        then:
        0 * _

        expect:
        dot.toString().empty
    }

    def 'a Value with no refusals contributes nothing'() {
        def dot = new StringBuilder()

        when:
        renderer.appendRefusals(dot, valueAt(new SourceLocation(AccessPath.of('s'))))

        then:
        0 * _

        expect:
        dot.toString().empty
    }

    def 'refusalAttributes: the message is carried verbatim as opaque text'() {
        when:
        def attributes = renderer.refusalAttributes(new Refusal(Subjects.none(), 'why not'))

        then:
        0 * _

        expect:
        attributes == [
                label    : 'why not',
                shape    : 'note',
                style    : 'filled,dashed',
                fillcolor: '#FFD6D6',
        ]
    }

    def 'render draws refusals only when asked, so the transforms view stays unchanged'() {
        def value = graph.apply(target('label', STRING))
        value.addInadmissible(new Refusal(Subjects.none(), 'refused candidate'))

        when:
        def without = renderer.render(graph.bipartiteView(), scope.encode()) { false }
        def with = renderer.render(graph.bipartiteView(), scope.encode(), { false }, true)

        then:
        0 * _

        expect:
        !without.contains('refused candidate')
        with.contains('refused candidate')
    }

    def 'rendering the same graph twice yields identical refusal output'() {
        def value = graph.apply(target('label', STRING))
        value.addInadmissible(new Refusal(Subjects.none(), 'one'))
        value.addInadmissible(new Refusal(Subjects.none(), 'two'))

        when:
        def first = renderer.render(graph.bipartiteView(), scope.encode(), { false }, true)
        def second = renderer.render(graph.bipartiteView(), scope.encode(), { false }, true)

        then:
        0 * _

        expect:
        first == second
    }

    private Value valueAt(final Location loc) {
        new Value(loc, scope, TypeUse.nonNull(STRING))
    }

    private AddValue leaf(final String slot, final TypeMirror type) {
        new AddValue(scope, new SourceLocation(AccessPath.of(slot)), TypeUse.nonNull(type))
    }

    private AddValue target(final String slot, final TypeMirror type) {
        new AddValue(scope, new TargetLocation(TargetPath.of(slot)), TypeUse.nonNull(type))
    }

    private PortBinding port(final String name, final TypeMirror type) {
        new PortBinding(new Port(name, TypeUse.nonNull(type)), leaf(name, type))
    }
}
