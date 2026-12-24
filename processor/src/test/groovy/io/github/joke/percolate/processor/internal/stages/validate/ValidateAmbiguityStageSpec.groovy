package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan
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

    def 'nothing is checked without a plan'() {
        def empty = new MapperContext(mapperType)

        when:
        stage.run(empty)

        then:
        0 * _

        expect:
        empty.diagnostics.empty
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
        graph.valueFor(scope, new TargetLocation(TargetPath.of(path)), new TypeUse(type, nullness, []))
    }

    private Value leaf() {
        graph.valueFor(scope, new SourceLocation(AccessPath.of('p')), TypeUse.nonNull(type))
    }

    private AddValue add(final Value value) {
        new AddValue(value.scope, value.loc, value.use)
    }

    private void seedRoot(final Operation operation) {
        graph.markReturnRoot(graph.outputOf(operation).get())
        ctx.plan = ExtractedPlan.extract(graph)
    }

    private Operation operation(final String label, final Value output, final Value... sources) {
        def ports = sources.toList().withIndex().collect { source, i ->
            new PortBinding(new Port('p' + i, source.use), add(source))
        }
        graph.apply(new AddOperation(label, Stub(Codegen), 1, false, ports, add(output),
                Optional.empty(), [] as Set, [], Optional.empty()))
    }
}
