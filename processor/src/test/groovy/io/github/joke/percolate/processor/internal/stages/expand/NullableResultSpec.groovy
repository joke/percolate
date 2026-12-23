package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Refusal
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetNames
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link NullableResult}: why a conversion with a nullable result does not feed a demand that is not nullable. */
@Tag('unit')
class NullableResultSpec extends Specification {

    TargetNames targetNames = Mock()
    Value demand = Mock()
    TypeMirror type = Mock()
    Scope scope = Mock()

    @Subject
    NullableResult nullableResult = new NullableResult(targetNames)

    def 'a declared target gets the three solutions'() {
        def spec = OperationSpec.of('conv(…)', Mock(Codegen), 1, [], type, Nullability.NULLABLE)

        when:
        def refusal = nullableResult.refusalFor(demand, spec, [binding(sourceLocation())])

        then:
        1 * targetNames.declaredTarget(demand) >> Optional.of("the target 'a' in map(X)")
        0 * _

        expect:
        refusal == new Refusal(Subjects.none(), "'conv(…)' cannot produce the target 'a' in map(X), because its result" +
                ' can be null and the target is not @Nullable. Make the target @Nullable, declare a defaultValue in' +
                ' @Map, or use a method whose result is not @Nullable')
    }

    def 'an intermediate value has no target to change'() {
        def spec = OperationSpec.of('conv(…)', Mock(Codegen), 1, [], type, Nullability.NULLABLE)

        when:
        def refusal = nullableResult.refusalFor(demand, spec, [binding(sourceLocation())])

        then:
        1 * targetNames.declaredTarget(demand) >> Optional.empty()
        1 * targetNames.describe(demand) >> "the target 'a' in map(X)"
        0 * _

        expect:
        refusal == new Refusal(Subjects.none(), "'conv(…)' is not used for the target 'a' in map(X), because its result" +
                ' can be null and the next conversion does not accept null. Use a method whose result is not @Nullable')
    }

    def 'a method that does not read the source is only a fallback'() {
        def spec = OperationSpec.of('conv(…)', Mock(Codegen), 1, [], type, Nullability.NULLABLE)

        when:
        def refusal = nullableResult.refusalFor(demand, spec, [binding(new TargetLocation(TargetPath.of('a')))])

        then:
        1 * targetNames.declaredTarget(demand) >> Optional.of('the return value')
        0 * _

        expect:
        refusal.fallback
    }

    def 'readsSource is #expected for #what'() {
        when:
        def result = nullableResult.readsSource(ports.collect { new PortBinding(it[0], new AddValue(scope, it[1], type,
                Nullability.NON_NULL)) })

        then:
        0 * _

        expect:
        result == expected

        where:
        what                        | expected | ports
        'no port'                   | false    | []
        'a source'                  | true     | [[port(), sourceLocation()]]
        'an intermediate value'     | false    | [[port(), new TargetLocation(TargetPath.of('a'))]]
        'only an ambient parameter' | false    | [[byName(), sourceLocation()]]
        'one source of two values'  | true     | [[port(), new TargetLocation(TargetPath.of('a'))], [port(), sourceLocation()]]
    }

    private static SourceLocation sourceLocation() {
        new SourceLocation(AccessPath.of('s'))
    }

    private static Port port() {
        Port.byType('value', null, Nullability.NON_NULL)
    }

    private static Port byName() {
        Port.byName('value', null, Nullability.NON_NULL, 'ambient')
    }

    private PortBinding binding(final location) {
        new PortBinding(Port.byType('value', type, Nullability.NON_NULL), new AddValue(scope, location, type,
                Nullability.NON_NULL))
    }
}
