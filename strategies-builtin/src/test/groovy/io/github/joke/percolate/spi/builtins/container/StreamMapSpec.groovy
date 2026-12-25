package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link StreamMap} over a mocked {@link ResolveCtx} and opaque type tokens: the mappings of a stream target come from
 * the views of the source.
 */
@Tag('unit')
class StreamMapSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeUse from = TypeUse.nonNull(Mock(TypeMirror, name: 'from'))
    TypeUse to = TypeUse.nonNull(Mock(TypeMirror, name: 'to'))
    TypeUse stream = TypeUse.nonNull(Mock(TypeMirror, name: 'stream'), from)
    TypeUse target = TypeUse.nonNull(Mock(TypeMirror, name: 'target'), to)

    def 'a target that is not a stream has no mapping'() {
        when:
        def rules = new StreamMap().rules(Goals.demanding(target, stream), ctx).toList()

        then:
        1 * ctx.isStream(target.type) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'each distinct stream view of the source gives a map and a flatMap rule from its non-null form'() {
        def source = TypeUse.nonNull(Mock(TypeMirror, name: 'source'))
        def nullable = stream.withNullness(io.github.joke.percolate.spi.Nullability.NULLABLE)
        def raw = TypeUse.nonNull(Mock(TypeMirror, name: 'raw'))
        def other = TypeUse.nonNull(Mock(TypeMirror, name: 'other'), from)

        when:
        def rules = new StreamMap().rules(Goals.demanding(target.withNullness(io.github.joke.percolate.spi.Nullability.NULLABLE), source), ctx)
                .toList()

        then:
        1 * ctx.isStream(target.type) >> true
        1 * ctx.viewsOf(source) >> java.util.stream.Stream.of(nullable, stream, raw, other)
        1 * ctx.isStream(nullable.type) >> true
        1 * ctx.isStream(stream.type) >> true
        1 * ctx.isStream(raw.type) >> true
        1 * ctx.isStream(other.type) >> false
        0 * _

        expect:
        rules*.label == ['map', 'flatMap']
        rules*.weight == [Weights.CONTAINER + Weights.TIE_BREAK, Weights.CONTAINER + 2 * Weights.TIE_BREAK]
        rules[0].premises == [Premise.from(stream), Premise.each(from, to)]
        rules[1].premises == [Premise.from(stream), Premise.each(from, target)]
        rules.every { it.codegen instanceof ScopeCodegen }
    }

    def 'the code of the mappings calls map and flatMap'() {
        def rules = new StreamMap().mappingsOf(stream, target).toList()

        expect:
        rules.collect {
            CodeBlock.of('$L\n', it.codegen.weave(CodeBlock.of('s'), 'v', CodeBlock.of('b'))).toString()
        } == ['s.map(v -> b)\n', 's.flatMap(v -> b)\n']
    }

    def 'a stream of nullable elements also takes a stream of elements that are never null'() {
        def nullable = TypeUse.nullable(to.type)
        IncomingValues inputs = Mock()

        when:
        def rules = new StreamMap().nullableElements(target, nullable).toList()
        def rendered = rules[0].codegen.render(inputs)

        then:
        1 * inputs.single() >> CodeBlock.of('x')
        0 * _

        expect:
        rules*.label == ['nullable elements']
        rules*.weight == [2 * Weights.TIE_BREAK]
        rules[0].premises == [Premise.from(TypeUse.nonNull(target.type, TypeUse.nonNull(to.type)))]
        rendered.toString() == 'x'
    }

    def 'the rules of a stream of nullable elements include that rule'() {
        when:
        def rules = new StreamMap()
                .rules(Goals.demanding(TypeUse.nonNull(target.type, TypeUse.nullable(to.type))), ctx).toList()

        then:
        1 * ctx.isStream(target.type) >> true
        0 * _

        expect:
        rules*.label == ['nullable elements']
    }

    def 'a stream of elements that are never null has no such rule'() {
        expect:
        new StreamMap().nullableElements(target, to).toList().empty
    }
}
