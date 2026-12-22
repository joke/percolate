package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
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
}
