package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.PortType
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link StreamMap} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): every seam question is stubbed on a mocked {@code ResolveCtx}, and every
 * {@link TypeMirror}/{@link TypeElement} is an opaque, never-interrogated token compared only by identity. No javac.
 */
@Tag('unit')
class StreamMapSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement streamElement = Mock()
    TypeMirror streamOfString = Mock()
    TypeMirror stringType = Mock()
    TypeMirror streamRawType = Mock()
    TypeMirror listOfString = Mock()

    def 'a Stream<B> demand emits scope-owning map and flatMap over a type-variable Stream<A> port'() {
        def expectedTemplate = PortType.app(streamElement, [PortType.variable(0)])

        when:
        def specs = new StreamMap().expand(Demands.demanding(TypeUse.nullable(streamOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def mapRendered = CodeBlock.of('$L\n', ((ScopeCodegen) specs.find { it.label == 'map' }.codegen)
                .weave(CodeBlock.of('$N', 's'), 'v', CodeBlock.of('$N', 'b'))).toString()
        def flatMapRendered = CodeBlock.of('$L\n', ((ScopeCodegen) specs.find { it.label == 'flatMap' }.codegen)
                .weave(CodeBlock.of('$N', 's'), 'v', CodeBlock.of('$N', 'b'))).toString()

        then:
        1 * ctx.isStream(streamOfString) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * streamElement.asType() >> streamRawType
        0 * _

        expect: 'exactly a map and a flatMap'
        specs.size() == 2

        and: 'map: child A -> String (B from the target) over the type-variable Stream<A> port'
        def map = specs.find { it.childScope.get().elementOut.type.is(stringType) }
        map != null
        map.codegen instanceof ScopeCodegen
        map.weight == Weights.CONTAINER + Weights.TIE_BREAK
        specs.every { it.output.nullness == Nullability.NON_NULL }
        map.output.type.is(streamOfString)
        map.ports[0].name == 'stream'
        map.ports[0].use.type.is(streamRawType)
        map.ports[0].template == expectedTemplate
        map.childScope.get().elementInTemplate == PortType.variable(0)
        mapRendered.contains('.map(')

        and: 'flatMap: child A -> Stream<String>'
        def flatMap = specs.find { it.childScope.get().elementOut.type.is(streamOfString) }
        flatMap != null
        flatMap.weight == Weights.CONTAINER + 2 * Weights.TIE_BREAK
        flatMap.ports[0].use.type.is(streamRawType)
        flatMap.ports[0].template == expectedTemplate
        flatMap.childScope.get().elementInTemplate == PortType.variable(0)
        flatMapRendered.contains('.flatMap(')
    }

    def 'the source port is a type-variable template, never a pre-resolved concrete type (work-list stays concrete)'() {
        when:
        def specs = new StreamMap().expand(Demands.demanding(TypeUse.nonNull(streamOfString, TypeUse.nonNull(stringType))), ctx)*.spec

        then:
        1 * ctx.isStream(streamOfString) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * streamElement.asType() >> streamRawType
        0 * _

        expect: 'every emitted port carries the App template — grounding, not the strategy, supplies the concrete source'
        specs.every { it.ports[0].template instanceof PortType.App }
    }

    def 'declines when the target is not a Stream'() {
        when:
        def specs = new StreamMap().expand(Demands.forTarget(listOfString), ctx).toList()

        then:
        1 * ctx.isStream(listOfString) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'declines when java.util.stream.Stream itself is not resolvable'() {
        when:
        def specs = new StreamMap().expand(Demands.forTarget(streamOfString), ctx).toList()

        then:
        1 * ctx.isStream(streamOfString) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> null
        0 * _

        expect:
        specs.empty
    }

    def 'the flatMap child element-out is the demanded target itself (flattening a wrapper element stream)'() {
        when:
        def specs = new StreamMap().expand(Demands.demanding(TypeUse.nonNull(streamOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def flatMap = specs.find { it.label == 'flatMap' }

        then:
        1 * ctx.isStream(streamOfString) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * streamElement.asType() >> streamRawType
        0 * _

        expect:
        flatMap.childScope.get().elementOut.type.is(streamOfString)

        and: 'map is labeled map, flatMap is labeled flatMap'
        specs*.label as Set == ['map', 'flatMap'] as Set
    }

    def 'a stream of nullable elements can be a stream of elements that are never null, with no code'() {
        when:
        def specs = new StreamMap().expand(Demands.demanding(TypeUse.nullable(streamOfString, TypeUse.nullable(stringType))), ctx)*.spec

        then:
        1 * ctx.isStream(streamOfString) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * streamElement.asType() >> streamRawType
        0 * _

        expect:
        specs*.label == ['map', 'flatMap', 'nullable elements']
        specs[0].childScope.get().elementOut == TypeUse.nullable(stringType)
        specs[1].childScope.get().elementOut == TypeUse.nonNull(streamOfString, TypeUse.nullable(stringType))
        verifyAll(specs[2]) {
            weight == 2 * Weights.TIE_BREAK
            ports == [new Port('stream', TypeUse.nonNull(streamOfString, TypeUse.nonNull(stringType)))]
            output == TypeUse.nonNull(streamOfString, TypeUse.nullable(stringType))
        }
        specs[2].codegen.render([single: { -> CodeBlock.of('s') }] as IncomingValues).toString() == 's'
    }
}
