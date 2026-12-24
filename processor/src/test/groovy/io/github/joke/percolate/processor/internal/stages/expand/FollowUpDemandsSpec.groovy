package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

/**
 * An operation that maps an element demands it only after its source is reachable. The graph is the real one, because
 * the question is about the graph itself.
 */
@Tag('unit')
class FollowUpDemandsSpec extends Specification {

    MapperGraph graph = new MapperGraph()
    Scope scope = new HarnessScope('m()')
    TypeUse element = TypeUse.nonNull(FakeType.declared('A'))
    TypeUse container = TypeUse.nonNull(FakeType.declared('ListOfA'))
    AddValue step = new AddValue(scope, new TargetLocation(TargetPath.of('step')), container)
    AddValue parameter = new AddValue(scope, new SourceLocation(AccessPath.of('s')), container)
    FollowUpDemands demands = new FollowUpDemands(graph)

    def 'the element is demanded one time, if the source is reachable'() {
        def mapping = map(parameter)

        when:
        demands.of(mapping)
        def first = demands.release()
        def second = demands.release()

        then:
        0 * _

        expect:
        first == [graph.elementResultOf(mapping).get()]
        second.empty
    }

    def 'the element waits until an operation makes the source reachable'() {
        def mapping = map(step)

        when:
        demands.of(mapping)
        def before = demands.release()
        land('open', step, [parameter], Optional.empty())
        def after = demands.release()

        then:
        0 * _

        expect:
        before.empty
        after == [graph.elementResultOf(mapping).get()]
    }

    def 'an element whose source is reachable does not wait for the source of a different one'() {
        def ready = map(parameter)

        when:
        demands.of(map(step))
        demands.of(ready)
        def released = demands.release()

        then:
        0 * _

        expect:
        released == [graph.elementResultOf(ready).get()]
    }

    def 'an operation demands its sources at once, and one that maps no element never waits'() {
        def open = land('open', step, [parameter], Optional.empty())

        when:
        def sources = demands.of(open)
        def released = demands.release()

        then:
        0 * _

        expect:
        sources == [graph.apply(parameter)]
        released.empty
    }

    def 'an operation that maps an element demands its sources at once'() {
        when:
        def sources = demands.of(map(step))

        then:
        0 * _

        expect:
        sources == [graph.apply(step)]
    }

    private Operation map(final AddValue source) {
        def output = new AddValue(scope, new TargetLocation(TargetPath.of(source.is(step) ? 'xs' : 'ys')), container)
        land('map', output, [source], Optional.of(new ChildScopeDecl(element, element, false)))
    }

    private Operation land(
            final String label, final AddValue output, final List<AddValue> sources, final Optional<ChildScopeDecl> child) {
        def ports = sources.collect { new PortBinding(new Port('source', container), it) }
        graph.apply(new AddOperation(
                label, Mock(Codegen), 1, false, ports, output, child, [] as Set, [], Optional.empty()))
    }
}
