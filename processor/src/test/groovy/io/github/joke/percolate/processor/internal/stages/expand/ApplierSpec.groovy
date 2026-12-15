package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.Value
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

/**
 * {@link Applier} unit-tested mock-only: the single mutation site delegates each delta to the graph and returns what
 * the graph lands, with no logic of its own.
 */
@Tag('unit')
class ApplierSpec extends Specification {

    @Subject
    Applier applier = new Applier()
    MapperGraph graph = Mock()

    def 'an AddOperation is landed through the graph and its operation returned'() {
        AddOperation delta = Mock()
        Operation operation = Mock()

        when:
        def landed = applier.apply(graph, delta)

        then:
        1 * graph.apply(delta) >> operation
        0 * _

        expect:
        landed.is(operation)
    }

    def 'a bare AddValue is landed through the graph and its value returned'() {
        AddValue delta = Mock()
        Value value = Mock()

        when:
        def landed = applier.apply(graph, delta)

        then:
        1 * graph.apply(delta) >> value
        0 * _

        expect:
        landed.is(value)
    }
}
