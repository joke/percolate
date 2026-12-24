package io.github.joke.percolate.reactor

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.reactor.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link FluxFromStream} unit-tested mock-only over the {@link ResolveCtx} type-query seam: every seam question is
 * verified with its exact argument and stubbed on a mocked {@code ResolveCtx}, and every {@link TypeMirror}/
 * {@link TypeElement} is an opaque, never-interrogated token compared only by identity. No javac. Strict interaction
 * counts (each ending {@code 0 * _}) pin the guard chain precisely.
 */
@Tag('unit')
class FluxFromStreamSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror to = Mock()
    TypeMirror elementType = Mock()
    TypeElement streamElement = Mock()
    TypeMirror streamOfElement = Mock()

    def 'declines a target that is not a Flux'() {
        when:
        def specs = new FluxFromStream().expand(Demands.demanding(TypeUse.nonNull(to)), ctx).toList()

        then:
        1 * ctx.isType(to, Reactors.FLUX) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'declines when java.util.stream.Stream is not on the compile classpath'() {
        when:
        def specs = new FluxFromStream().expand(Demands.demanding(TypeUse.nonNull(to, TypeUse.nonNull(elementType))), ctx).toList()

        then:
        1 * ctx.isType(to, Reactors.FLUX) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> null
        0 * _

        expect:
        specs.empty
    }

    def 'emits a fromStream operation converting a concrete Stream<T> into Flux<T>'() {
        when:
        def specs = new FluxFromStream().expand(Demands.demanding(TypeUse.nullable(to, TypeUse.nonNull(elementType))), ctx)*.spec

        then:
        1 * ctx.isType(to, Reactors.FLUX) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * ctx.declaredType(streamElement, elementType) >> streamOfElement
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.label == 'fromStream'
        spec.codegen instanceof OperationCodegen
        spec.weight == Weights.CONTAINER
        spec.childScope.empty
        spec.ports.size() == 1
        spec.ports[0].name == 'stream'
        spec.ports[0].use.type.is(streamOfElement)
        spec.ports[0].use.nullness == Nullability.NON_NULL
        spec.output.type.is(to)
        spec.output.nullness == Nullability.NON_NULL
        ((OperationCodegen) spec.codegen).render(singleInput(CodeBlock.of('$N', 'source'))).toString() ==
                'reactor.core.publisher.Flux.fromStream(source)'
    }

    def 'refuses @Nullable elements for a declared target: #words'() {
        when:
        def offers = new FluxFromStream().expand(Demands.demanding(TypeUse.nonNull(to, TypeUse.nullable(elementType)), null, words), ctx).toList()

        then:
        1 * ctx.isType(to, Reactors.FLUX) >> true
        0 * _

        expect:
        offers*.message == messages
        offers.every { it.subject == Subjects.none() }

        where:
        words        | messages
        null         | []
        'the target' | ['the elements of the target can be null, but a Flux cannot contain null. Remove @Nullable from' +
                                ' the element type, and use a conversion whose result is not @Nullable']
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
