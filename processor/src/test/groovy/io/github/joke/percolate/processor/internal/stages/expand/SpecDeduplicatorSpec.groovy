package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror

/**
 * The structural dedup both {@link TargetProducer} and {@link SourcePathDescender} apply to an over-emitted offer
 * set. Lifted out of {@code TargetProducerSpec} by change {@code tighten-testability-conventions}, when the two
 * statics became instance methods on a collaborator both callers hold.
 */
@Tag('unit')
class SpecDeduplicatorSpec extends Specification {

    SpecDeduplicator deduplicator = new SpecDeduplicator()

    Codegen codegen = Mock()
    TypeMirror valueType = Mock()

    def 'dedup drops duplicate structural signatures, preserving first-seen order'() {
        def port = new Port('x', TypeUse.nonNull(valueType))
        def specA = OperationSpec.of('op', codegen, 1, [port], TypeUse.nonNull(valueType))
        def specDup = OperationSpec.of('op', codegen, 1, [port], TypeUse.nonNull(valueType))
        def specB = OperationSpec.of('other', codegen, 1, [port], TypeUse.nonNull(valueType))

        when:
        def deduplicated = deduplicator.dedup([specA, specDup, specB])

        then:
        0 * _

        expect:
        deduplicated == [specA, specB]
    }

    def 'dedup keeps equal calls of different receivers, and equal operations with different weights'() {
        def method = new ResolvedMethod(Mock(ExecutableElement), valueType, [], [])
        def own = call(method, ThisReceiver.INSTANCE)
        def used = call(method, Mock(Receiver))
        def light = OperationSpec.of('op', codegen, 1, [], TypeUse.nonNull(valueType))
        def heavy = OperationSpec.of('op', codegen, 2, [], TypeUse.nonNull(valueType))

        when:
        def deduplicated = deduplicator.dedup([own, used, call(method, ThisReceiver.INSTANCE), light, heavy])

        then:
        0 * _

        expect:
        deduplicated == [own, used, light, heavy]
    }

    def 'dedup of an empty offer set is empty'() {
        when:
        def deduplicated = deduplicator.dedup([])

        then:
        0 * _

        expect:
        deduplicated.empty
    }

    def 'signature combines label, call target, output type, weight and port shapes'() {
        def port = new Port('x', TypeUse.nonNull(valueType))
        def spec = OperationSpec.of('op', codegen, 1, [port], TypeUse.nonNull(valueType))

        when:
        def signature = deduplicator.signature(spec)

        then:
        0 * _

        expect:
        signature == ['op', Optional.empty(), valueType.toString(), 1, "x:${valueType}!".toString()]
    }

    def 'signature of a zero-port spec carries an empty port section'() {
        def spec = OperationSpec.of('op', codegen, 1, [], TypeUse.nonNull(valueType))

        when:
        def signature = deduplicator.signature(spec)

        then:
        0 * _

        expect:
        signature == ['op', Optional.empty(), valueType.toString(), 1, '']
    }

    private OperationSpec call(final ResolvedMethod method, final Receiver receiver) {
        OperationSpec.callOf(
                'map(…)', codegen, 1, [], TypeUse.nonNull(valueType), new MethodCandidate(method, receiver))
    }
}
