package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link ValidateAmbiguityStage} on a real in-memory graph: each value that the cost does not decide is one error that
 * names the method, the target and the routes.
 */
@Tag('unit')
class ValidateAmbiguityStageSpec extends Specification {

    TypeMirror type = FakeType.declared('T')
    TypeElement mapperType = Mock()
    MapperGraph graph = new MapperGraph()
    MapperContext ctx = new MapperContext(mapperType)
    MethodScope scope = new MethodScope(FakeElements.resolved(FakeElements.method('map', type)))

    @Subject
    ValidateAmbiguityStage stage = new ValidateAmbiguityStage()

    def 'two equal routes are one deferrable error that names the method, the target and both routes'() {
        def name = target('name')
        operation('b', name, leaf())
        operation('a', name, leaf())
        seedRoot(operation('build', target(''), name))

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics == [Diagnostic.error(Subjects.none(),
                "ambiguous conversion to T for the target 'name' in ${scope.encode()}: 'a' and 'b' have the same cost." +
                        ' Remove one of them, or add a method that does the whole conversion in one step')]
    }

    def 'equal messages are reported one time'() {
        def values = [Nullability.NON_NULL, Nullability.NULLABLE].collect { target('name', it) }
        values.each {
            operation('a', it, leaf())
            operation('b', it, leaf())
        }
        seedRoot(operation('build', target(''), *values))

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
    }

    def 'a plan without equal routes has no error'() {
        seedRoot(operation('a', target(''), leaf()))

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'nothing is checked after a different error'() {
        operation('a', target(''), leaf())
        seedRoot(operation('b', target(''), leaf()))
        def earlier = Diagnostic.error(Subjects.none(), 'earlier')
        ctx.report(earlier)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics == [earlier]
    }

    def 'nothing is checked without a graph'() {
        def empty = new MapperContext(mapperType)

        when:
        stage.run(empty)

        then:
        0 * _

        expect:
        empty.diagnostics.empty
    }

    def 'the place of #location is "#expected"'() {
        def value = graph.valueFor(scope, location, type, Nullability.NON_NULL)

        when:
        def place = stage.place(graph, value)

        then:
        0 * _

        expect:
        place == expected

        where:
        location                                                      | expected
        new TargetLocation(new TargetPath([]))                        | 'the return value'
        new TargetLocation(new TargetPath([Port.ARGUMENT]))           | 'the return value'
        new TargetLocation(new TargetPath(['a', 'b']))                | "the target 'a.b'"
        new TargetLocation(new TargetPath(['a', 'b', Port.ARGUMENT])) | "the target 'a.b'"
        new SourceLocation(new AccessPath(['p', 'zip']))              | "the source 'zip'"
    }

    def 'the place in a child scope is an element of the target of its owner'() {
        def owner = operation('map', target('names'), true, leaf())
        def childRoot = owner.childScope.get().returnRoot

        when:
        def place = stage.place(graph, childRoot)
        def method = stage.methodScope(childRoot.scope)

        then:
        0 * _

        expect:
        place == "an element of the target 'names'"
        method.is(scope)
    }

    def 'the route of a call is the method with its declaring type'() {
        ExecutableElement method = [getEnclosingElement: { -> FakeElements.simpleElement('a.Used') },
                                    toString           : { -> 'map(X)' }] as ExecutableElement
        def callTarget = new MethodCandidate(new ResolvedMethod(method, type, [], []), ThisReceiver.INSTANCE)
        def call = graph.apply(new AddOperation('map(…)', Stub(Codegen), 1, false, [], add(target('')), Optional.empty(),
                [] as Set, [], Optional.of(callTarget)))

        when:
        def route = stage.route(call)

        then:
        0 * _

        expect:
        route == "'a.Used.map(X)'"
    }

    private Value target(final String path, final Nullability nullness = Nullability.NON_NULL) {
        graph.valueFor(scope, new TargetLocation(TargetPath.of(path)), type, nullness)
    }

    private Value leaf() {
        graph.valueFor(scope, new SourceLocation(AccessPath.of('p')), type, Nullability.NON_NULL)
    }

    private AddValue add(final Value value) {
        new AddValue(value.scope, value.loc, value.type(), value.nullness())
    }

    private void seedRoot(final Operation operation) {
        graph.markReturnRoot(graph.outputOf(operation).get())
        ctx.graph = graph
    }

    private Operation operation(final String label, final Value output, final boolean mapping = false, final Value... sources) {
        def ports = sources.toList().withIndex().collect { source, i ->
            new PortBinding(new Port('p' + i, type, source.nullness()), add(source))
        }
        def child = mapping
                ? Optional.of(new ChildScopeDecl(type, Nullability.NON_NULL, type, Nullability.NON_NULL))
                : Optional.empty()
        graph.apply(new AddOperation(label, Stub(Codegen), 1, false, ports, add(output), child, [] as Set, [],
                Optional.empty()))
    }
}
