package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.NullnessOptions
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.model.MapperShape
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/**
 * What a strategy learns about a demand does not depend on the order of the expansion. One assembly declares the member
 * {@code x} as {@code Mono}, and a second one as {@code Flux}, which a conversion makes from a {@code Mono}. The
 * {@code Mono} of the conversion is a step, and not the declared target of the first assembly.
 */
@Tag('unit')
class DeclaredTargetSpec extends Specification {

    static final TypeMirror VIEW = FakeType.declared('View')
    static final TypeMirror MONO = FakeType.declared('Mono')
    static final TypeMirror FLUX = FakeType.declared('Flux')

    NullabilityResolver resolver = [resolve: { TypeMirror type, def scope -> TypeUse.nonNull(type) }] as NullabilityResolver
    Types types = [isAssignable: { TypeMirror from, TypeMirror to -> from.is(to) }] as Types
    List<String> demands = []

    def 'a step is not the declared target, if the strategies are asked in the order #order'() {
        def ctx = new MapperContext(Stub(TypeElement))
        ctx.shape = new MapperShape(Stub(TypeElement), [FakeElements.resolved(FakeElements.method('map', VIEW))])
        def all = [mono: producer(VIEW, Port.subTarget('x', TypeUse.nonNull(MONO))),
                   flux: producer(VIEW, Port.subTarget('x', TypeUse.nonNull(FLUX))),
                   wrap: producer(FLUX, Port.byType('mono', TypeUse.nonNull(MONO))),
                   see : recorder()]

        when:
        new ExpandStage(order.collect { all[it] }, [], types, Stub(Elements), resolver, options()).run(ctx)

        then:
        0 * _

        expect:
        demands.toSorted() == [
                "Flux is the target 'x' in map()",
                'Mono is a step',
                "Mono is the target 'x' in map()",
                'View is the return value in map()',
        ]

        where:
        order << ['mono', 'flux', 'wrap', 'see'].permutations()
    }

    private ExpansionStrategy recorder() {
        strategy { ProduceDemand demand ->
            demands << demand.target().type.toString() + ' is ' + demand.declaredTarget().orElse('a step')
            []
        }
    }

    private ExpansionStrategy producer(final TypeMirror output, final Port port) {
        def offer = Offer.of(OperationSpec.of(
                "from $port.use.type", Stub(Codegen), 1, [port], TypeUse.nonNull(output)))
        strategy { ProduceDemand demand -> demand.target().type.is(output) ? [offer] : [] }
    }

    private ExpansionStrategy strategy(final Closure<List<Offer>> offers) {
        [expand: { ProduceDemand demand, ResolveCtx ctx -> offers(demand).stream() }] as ExpansionStrategy
    }

    private ProcessorOptions options() {
        ProcessorOptions.builder().nullness(new NullnessOptions([] as Set, [] as Set, Nullability.NON_NULL, false)).raw([:]).build()
    }
}
