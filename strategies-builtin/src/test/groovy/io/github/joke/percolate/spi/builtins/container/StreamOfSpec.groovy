package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.Nullability.NON_NULL
import static io.github.joke.percolate.spi.Nullability.NULLABLE

/** {@link StreamOf}: one value becomes a Stream in one step. */
@Tag('unit')
class StreamOfSpec extends Specification {

    ResolveCtx ctx = Mock()
    StreamOf streamOf = new StreamOf()
    TypeMirror streamType = Mock()
    TypeMirror elementType = Mock()

    def 'offers Stream.of, and Stream.ofNullable for a slightly higher weight if the source is nullable'() {
        when:
        def specs = streamOf.expand(demand(NULLABLE), ctx)*.spec

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        0 * _

        expect:
        specs*.label == ['Stream.of', 'Stream.ofNullable']
        specs*.weight == [Weights.CONTAINER, Weights.CONTAINER + Weights.TIE_BREAK]
        specs*.ports*.get(0)*.use*.nullness == [NON_NULL, NULLABLE]
        specs*.output.nullness == [NON_NULL, NON_NULL]
        specs.every { !it.partial && it.output.type.is(streamType) && it.ports[0].use.type.is(elementType) }
        specs*.codegen*.render(input()).collect { "$it" as String } ==
                ['java.util.stream.Stream.of(x)', 'java.util.stream.Stream.ofNullable(x)']
    }

    def 'offers only Stream.of for a non-null source, so a nullable conversion result never makes an empty stream'() {
        when:
        def specs = streamOf.expand(demand(NON_NULL), ctx)*.spec

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        0 * _

        expect:
        specs*.label == ['Stream.of']
        specs*.ports*.get(0)*.use*.nullness == [NON_NULL]
    }

    def 'both weigh more for nullable elements, so that null gives null instead of a container with a null element'() {
        when:
        def specs = streamOf.expand(Demands.demanding(TypeUse.nonNull(streamType, TypeUse.nullable(elementType)),
                TypeUse.nullable(elementType)), ctx)*.spec

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        0 * _

        expect:
        specs*.label == ['Stream.of', 'Stream.ofNullable']
        specs*.weight == [Weights.CONTAINER + Weights.TIE_BREAK, Weights.CONTAINER + 2 * Weights.TIE_BREAK]
    }

    def 'an element that is null never becomes an empty stream'() {
        when:
        def nullness = streamOf.valueNullness(
                Demands.element(TypeUse.nonNull(streamType), TypeUse.nullable(elementType)))

        then:
        0 * _

        expect:
        nullness == NON_NULL
    }

    def 'offers only Stream.ofNullable for a #nullness array, because Stream.of makes a stream of its elements'() {
        when:
        def specs = streamOf.expand(demand(nullness), ctx)*.spec

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> true
        0 * _

        expect:
        specs*.label == ['Stream.ofNullable']
        specs*.ports*.get(0)*.use*.nullness == [accepted]

        where:
        nullness | accepted
        NULLABLE | NULLABLE
        NON_NULL | NON_NULL
    }

    def 'valueNullness is NON_NULL for a demand without a source'() {
        when:
        def nullness = streamOf.valueNullness(Demands.forTarget(streamType))

        then:
        0 * _

        expect:
        nullness == NON_NULL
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

    private ProduceDemand demand(final Nullability sourceNullness) {
        Demands.demanding(TypeUse.nullable(streamType, TypeUse.nonNull(elementType)), new TypeUse(Mock(TypeMirror), sourceNullness, []))
    }
}
