package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link FluxMap}: the mappings of a Flux target come from the views of the source. */
@Tag('unit')
class FluxMapSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror inner = Mock(name: 'inner')
    TypeMirror item = Mock(name: 'item')
    TypeMirror declared = Mock(name: 'declared')

    def 'a goal for a different target gets no mapping'() {
        when:
        def rules = new FluxMap().rules(Goals.demanding(TypeUse.nonNull(wanted), TypeUse.nonNull(inner)), ctx).toList()

        then:
        1 * ctx.isType(wanted, Reactors.FLUX) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'each distinct Flux view of the source gives a map and a flatMap rule from its non-null form'() {
        def from = TypeUse.nonNull(item)
        def flux = TypeUse.nonNull(inner, from)
        def raw = TypeUse.nonNull(Mock(TypeMirror, name: 'raw'))
        def other = TypeUse.nonNull(Mock(TypeMirror, name: 'other'), from)
        def source = TypeUse.nonNull(declared)
        def target = TypeUse.nullable(wanted, TypeUse.nullable(Mock(TypeMirror, name: 'to')))

        when:
        def rules = new FluxMap().rules(Goals.demanding(target, source), ctx).toList()

        then:
        1 * ctx.isType(wanted, Reactors.FLUX) >> true
        1 * ctx.viewsOf(source) >> java.util.stream.Stream.of(flux.withNullness(Nullability.NULLABLE), flux, raw, other)
        2 * ctx.isType(inner, Reactors.FLUX) >> true
        1 * ctx.isType(raw.type, Reactors.FLUX) >> true
        1 * ctx.isType(other.type, Reactors.FLUX) >> false
        0 * _

        expect:
        rules*.label == ['map', 'flatMap']
        rules*.weight == [Weights.CONTAINER + Weights.TIE_BREAK, Weights.CONTAINER + 2 * Weights.TIE_BREAK]
        rules[0].premises == [Premise.from(flux), Premise.each(from, target.argument(0).withNullness(Nullability.NON_NULL))]
        rules[1].premises == [Premise.from(flux), Premise.each(from, target.withNullness(Nullability.NON_NULL))]
        rules.collect {
            CodeBlock.of('$L\n', it.codegen.weave(CodeBlock.of('f'), 'v', CodeBlock.of('b'))).toString()
        } == ['f.map(v -> b)\n', 'f.flatMap(v -> b)\n']
    }
}
