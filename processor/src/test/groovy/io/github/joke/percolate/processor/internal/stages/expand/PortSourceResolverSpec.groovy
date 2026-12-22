package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link PortSourceResolver} unit-tested by mocking {@link SourceCandidates} and {@link OperationLander} — resolves
 * one port's feeding source by its declared axes (design D5 of change {@code decouple-engine-from-strategy-semantics}):
 * a sub-target port mints a child demand; otherwise the port's selector picks the lookup and its on-miss rule decides
 * what a miss means, including recording a {@code REQUIRE} refusal on the demanded output.
 */
@Tag('unit')
class PortSourceResolverSpec extends Specification {

    SourceCandidates sourceCandidates = Mock()
    OperationLander operationLander = Mock()
    PortSourceResolver resolver = new PortSourceResolver(sourceCandidates, operationLander)

    Scope scope = Mock()
    Value output = Mock()
    TypeMirror portType = Mock()
    OperationSpec spec = OperationSpec.of('call', Mock(Codegen), 1, [], Mock(TypeMirror), Nullability.NON_NULL)

    def 'a sub-target port mints a fresh child-target demand at the child location, touching no collaborator'() {
        def port = Port.subTarget('addr', portType, Nullability.NON_NULL)

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        1 * output.getScope() >> scope
        0 * _

        expect:
        result == new AddValue(scope, Location.child('root', 'addr'), portType, Nullability.NON_NULL)
    }

    def 'a BY_TYPE/MINT port with a matching in-scope source reuses it'() {
        def port = new Port('src', portType, Nullability.NON_NULL)
        Value matched = Mock()
        AddValue reused = new AddValue(scope, Mock(Location), portType, Nullability.NON_NULL)

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        1 * output.getScope() >> scope
        1 * sourceCandidates.matchingSource(scope, port, null) >> matched
        1 * operationLander.reuse(matched) >> reused
        0 * _

        expect:
        result.is(reused)
    }

    def 'a BY_TYPE/DECLINE port with no in-scope source declines — the operation does not apply'() {
        def port = Port.byTypeOrDecline('src', portType, Nullability.NON_NULL)

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        1 * output.getScope() >> scope
        1 * sourceCandidates.matchingSource(scope, port, null) >> null
        0 * _

        expect:
        result == null
    }

    def 'a BY_TYPE/MINT port with no in-scope source mints a fresh intermediate at the output location'() {
        def port = new Port('src', portType, Nullability.NON_NULL)
        def outputLoc = new TargetLocation(TargetPath.of(''))

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        2 * output.getScope() >> scope
        1 * sourceCandidates.matchingSource(scope, port, null) >> null
        1 * output.loc >> outputLoc
        0 * _

        expect:
        result == new AddValue(scope, outputLoc, portType, Nullability.NON_NULL)
    }

    def 'a BY_NAME/REQUIRE port with a resolved binding reuses it, touching no BY_TYPE path'() {
        def port = Port.byName('order', portType, Nullability.NON_NULL, 'order')
        Value bound = Mock()
        AddValue reused = new AddValue(scope, Mock(Location), portType, Nullability.NON_NULL)

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        1 * output.getScope() >> scope
        1 * sourceCandidates.byNameSource(scope, port) >> bound
        1 * operationLander.reuse(bound) >> reused
        0 * _

        expect:
        result.is(reused)
    }

    def 'a BY_NAME/REQUIRE port with no resolvable binding records a refusal naming the unbound binding name'() {
        def port = Port.byName('order', portType, Nullability.NON_NULL, 'order')

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        2 * output.getScope() >> scope
        1 * sourceCandidates.byNameSource(scope, port) >> null
        1 * sourceCandidates.byNameDeclaredType(scope, port) >> Optional.empty()
        1 * output.addInadmissible { refusal ->
            verifyAll(refusal) {
                subject.is(Subjects.none())
                message.contains("port 'order'")
                message.contains("'order'")
            }
        }
        0 * _

        expect:
        result == null
    }

    def 'a BY_NAME/REQUIRE port with a mismatched binding type records a refusal naming both types'() {
        def port = Port.byName('order', portType, Nullability.NON_NULL, 'order')
        TypeMirror declaredType = Mock()

        when:
        def result = resolver.sourceForPort(output, 'root', port, null, spec)

        then:
        2 * output.getScope() >> scope
        1 * sourceCandidates.byNameSource(scope, port) >> null
        1 * sourceCandidates.byNameDeclaredType(scope, port) >> Optional.of(declaredType)
        1 * output.addInadmissible { refusal ->
            verifyAll(refusal) {
                subject.is(Subjects.none())
                message.contains(declaredType.toString())
                message.contains(portType.toString())
            }
        }
        0 * _

        expect:
        result == null
    }

    def 'a pinned source is passed through to SourceCandidates ranking'() {
        def port = new Port('src', portType, Nullability.NON_NULL)
        Value pinned = Mock()
        Value matched = Mock()
        AddValue reused = new AddValue(scope, Mock(Location), portType, Nullability.NON_NULL)

        when:
        def result = resolver.sourceForPort(output, 'root', port, pinned, spec)

        then:
        1 * output.getScope() >> scope
        1 * sourceCandidates.matchingSource(scope, port, pinned) >> matched
        1 * operationLander.reuse(matched) >> reused
        0 * _

        expect:
        result.is(reused)
    }

    def 'a refusal for a call on the mapper is positioned at the called method, without naming the call'() {
        ExecutableElement method = Mock()
        TypeElement mapperType = Mock()
        def call = call(method, ThisReceiver.INSTANCE)

        when:
        def position = Subjects.resolve(resolver.refusalSubject(call), mapperType)
        def suffix = resolver.callSuffix(call)

        then:
        0 * _

        expect:
        position.element.is(method)
        suffix == ''
    }

    def 'a refusal for a call on another receiver is positioned at the mapper and names the call'() {
        TypeElement mapperType = Mock()
        def call = call(Mock(ExecutableElement), Mock(Receiver))

        when:
        def position = Subjects.resolve(resolver.refusalSubject(call), mapperType)
        def suffix = resolver.callSuffix(call)

        then:
        0 * _

        expect:
        position.element.is(mapperType)
        suffix == ' (required by view)'
    }

    private OperationSpec call(ExecutableElement method, Receiver receiver) {
        def candidate = new MethodCandidate(new ResolvedMethod(method, portType, [], []), receiver)
        OperationSpec.callOf('view', Mock(Codegen), 1, [], portType, Nullability.NON_NULL, candidate)
    }
}
