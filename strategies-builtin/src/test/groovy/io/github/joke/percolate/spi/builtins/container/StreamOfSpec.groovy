package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.Nullability.NON_NULL
import static io.github.joke.percolate.spi.Nullability.NULLABLE
import static io.github.joke.percolate.spi.Nullability.UNKNOWN

/** {@link StreamOf}: one value becomes a Stream in one step. */
@Tag('unit')
class StreamOfSpec extends Specification {

    ResolveCtx ctx = Mock()
    StreamOf streamOf = new StreamOf()
    TypeMirror streamType = Mock()
    TypeMirror elementType = Mock()

    def 'offers Stream.of for a value that is not null, and Stream.ofNullable for a slightly higher weight'() {
        when:
        def specs = streamOf.expand(Demands.forTarget(streamType), ctx)*.spec

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.typeArgument(streamType, 0) >> elementType
        1 * ctx.isArray(elementType) >> false
        0 * _

        expect:
        specs*.label == ['Stream.of', 'Stream.ofNullable']
        specs*.weight == [Weights.CONTAINER, Weights.CONTAINER + Weights.TIE_BREAK]
        specs*.ports*.get(0)*.nullness == [NON_NULL, NULLABLE]
        specs*.outputNullness == [NON_NULL, NON_NULL]
        specs.every { !it.partial && it.outputType.is(streamType) && it.ports[0].type.is(elementType) }
        specs*.codegen*.render(input()).collect { "$it" as String } ==
                ['java.util.stream.Stream.of(x)', 'java.util.stream.Stream.ofNullable(x)']
    }

    def 'offers only Stream.ofNullable for an array, because Stream.of makes a stream of its elements'() {
        when:
        def specs = streamOf.expand(Demands.forTarget(streamType), ctx)*.spec

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.typeArgument(streamType, 0) >> elementType
        1 * ctx.isArray(elementType) >> true
        0 * _

        expect:
        specs*.label == ['Stream.ofNullable']
    }

    def 'elementNullness is #expected for a stream whose elements are #declared'() {
        when:
        def nullness = streamOf.elementNullness(elementType, Demands.withElementNullness(streamType, declared))

        then:
        0 * _

        expect:
        nullness == expected

        where:
        declared | expected
        NULLABLE | NULLABLE
        NON_NULL | NON_NULL
        UNKNOWN  | NON_NULL
    }

    def 'offers nothing for a target that is not a Stream'() {
        when:
        def offers = streamOf.expand(Demands.forTarget(elementType), ctx).toList()

        then:
        1 * ctx.isStream(elementType) >> false
        0 * _

        expect:
        offers.empty
    }

    private static IncomingValues input() {
        [single: { -> CodeBlock.of('x') }] as IncomingValues
    }
}
