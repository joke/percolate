package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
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
        def specs = streamOf.rules(demand(NULLABLE), ctx).toList()

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        2 * ctx.isSameType({ it != null }, elementType) >> true
        0 * _

        expect:
        specs*.label == ['Stream.of', 'Stream.ofNullable']
        specs*.weight == [Weights.CONTAINER, Weights.CONTAINER + Weights.TIE_BREAK]
        specs*.premises*.get(0)*.type*.nullness == [NON_NULL, NULLABLE]
        specs.every { !it.partial && it.premises[0].type.type.is(elementType) }
        specs*.codegen*.render(input()).collect { "$it" as String } ==
                ['java.util.stream.Stream.of(x)', 'java.util.stream.Stream.ofNullable(x)']
    }

    def 'offers only Stream.of for a non-null source, so a nullable conversion result never makes an empty stream'() {
        when:
        def specs = streamOf.rules(demand(NON_NULL), ctx).toList()

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        2 * ctx.isSameType({ it != null }, elementType) >> true
        0 * _

        expect:
        specs*.label == ['Stream.of']
        specs*.premises*.get(0)*.type*.nullness == [NON_NULL]
    }

    def 'both weigh more for nullable elements, so that null gives null instead of a container with a null element'() {
        when:
        def specs = streamOf.rules(Goals.demanding(TypeUse.nonNull(streamType, TypeUse.nullable(elementType)),
                TypeUse.nullable(elementType)), ctx).toList()

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        2 * ctx.isSameType({ it != null }, elementType) >> true
        0 * _

        expect:
        specs*.label == ['Stream.of', 'Stream.ofNullable']
        specs*.weight == [Weights.CONTAINER + Weights.TIE_BREAK, Weights.CONTAINER + 2 * Weights.TIE_BREAK]
    }

    def 'a value of a subtype weighs one step more'() {
        TypeMirror sourceType = Mock()
        def element = TypeUse.nonNull(elementType)

        when:
        def specs = streamOf.rules(
                Goals.demanding(TypeUse.nonNull(streamType, element), TypeUse.nonNull(sourceType)), ctx).toList()

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> false
        2 * ctx.isSameType(sourceType, elementType) >> false
        2 * ctx.fits(TypeUse.nonNull(sourceType), element) >> true
        2 * ctx.isArray(sourceType) >> false
        2 * ctx.isIterable(sourceType) >> false
        2 * ctx.isOptional(sourceType) >> false
        2 * ctx.isStream(sourceType) >> false
        2 * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> false
        0 * _

        expect:
        specs*.weight == [Weights.CONTAINER + Weights.STEP]
    }

    def 'a container is no single value of a type that hides its elements'() {
        TypeMirror sourceType = Mock()
        def element = TypeUse.nonNull(elementType)

        when:
        def offers = streamOf.rules(
                Goals.demanding(TypeUse.nonNull(streamType, element), TypeUse.nonNull(sourceType)), ctx).toList()

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isSameType(sourceType, elementType) >> false
        1 * ctx.fits(TypeUse.nonNull(sourceType), element) >> true
        1 * ctx.isArray(sourceType) >> true
        0 * _

        expect:
        offers.empty
    }

    def 'an element that is null never becomes an empty stream'() {
        when:
        def nullness = streamOf.valueNullness(
                Goals.element(TypeUse.nonNull(streamType), TypeUse.nullable(elementType)))

        then:
        0 * _

        expect:
        nullness == NON_NULL
    }

    def 'offers only Stream.ofNullable for a #nullness array, because Stream.of makes a stream of its elements'() {
        when:
        def specs = streamOf.rules(demand(nullness), ctx).toList()

        then:
        1 * ctx.isStream(streamType) >> true
        1 * ctx.isArray(elementType) >> true
        2 * ctx.isSameType({ it != null }, elementType) >> true
        0 * _

        expect:
        specs*.label == ['Stream.ofNullable']
        specs*.premises*.get(0)*.type*.nullness == [accepted]

        where:
        nullness | accepted
        NULLABLE | NULLABLE
        NON_NULL | NON_NULL
    }

    def 'valueNullness is NON_NULL for a demand without a source'() {
        when:
        def nullness = streamOf.valueNullness(Goals.forTarget(streamType))

        then:
        0 * _

        expect:
        nullness == NON_NULL
    }

    def 'offers nothing for a target that is not a Stream'() {
        when:
        def offers = streamOf.rules(Goals.forTarget(elementType), ctx).toList()

        then:
        1 * ctx.isStream(elementType) >> false
        0 * _

        expect:
        offers.empty
    }

    private static IncomingValues input() {
        [single: { -> CodeBlock.of('x') }] as IncomingValues
    }

    private Goal demand(final Nullability sourceNullness) {
        Goals.demanding(TypeUse.nullable(streamType, TypeUse.nonNull(elementType)), new TypeUse(Mock(TypeMirror), sourceNullness, []))
    }
}
