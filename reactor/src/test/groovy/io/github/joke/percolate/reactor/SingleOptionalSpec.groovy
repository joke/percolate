package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link SingleOptional}: a Mono gives a Mono of an Optional. */
@Tag('unit')
class SingleOptionalSpec extends Specification {

    static final String MONO = 'reactor.core.publisher.Mono'

    ResolveCtx ctx = Mock()
    Presence presence = Mock()
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror optional = Mock(name: 'optional')
    TypeMirror source = Mock(name: 'source')
    TypeMirror item = Mock(name: 'item')
    TypeMirror other = Mock(name: 'other')

    @Subject
    SingleOptional strategy = new SingleOptional()

    def optionalType = TypeUse.nonNull(optional, TypeUse.nonNull(other))
    def target = TypeUse.nonNull(wanted, optionalType)
    def sourceType = TypeUse.nonNull(source, TypeUse.nonNull(item))

    def 'a Mono gives a Mono of an Optional by a mapping of its value'() {
        when:
        def rules = strategy.rules(Goals.demanding(TypeUse.nullable(wanted, optionalType), sourceType), ctx).toList()
        def code = (rules.first().codegen as ScopeCodegen)
                .weave(CodeBlock.of('m'), 'item', CodeBlock.of('item'))

        then:
        1 * ctx.isType(wanted, MONO) >> true
        1 * ctx.containerOf(optionalType) >> Optional.of(new ContainerView(presence, optionalType))
        1 * ctx.isOptional(optional) >> true
        1 * ctx.containerOf(sourceType) >> Optional.of(new ContainerView(presence, sourceType))
        1 * ctx.isType(source, MONO) >> true
        1 * ctx.isSameType(item, other) >> false
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'm.map(item -> item).singleOptional()\n'
        verifyAll((Rule) rules.first()) {
            kind == Rule.Kind.PRESENT
            label == 'singleOptional'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.present(TypeUse.nonNull(item), TypeUse.nonNull(other))]
        }
    }

    def 'a target that is no Mono gets no rule'() {
        when:
        def rules = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType(wanted, MONO) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a Mono of a value that is no Optional gets no rule'() {
        when:
        def rules = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType(wanted, MONO) >> true
        1 * ctx.containerOf(optionalType) >> Optional.of(new ContainerView(presence, optionalType))
        1 * ctx.isOptional(optional) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a source that is no Mono gets no rule'() {
        when:
        def rules = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType(wanted, MONO) >> true
        1 * ctx.containerOf(optionalType) >> Optional.of(new ContainerView(presence, optionalType))
        1 * ctx.isOptional(optional) >> true
        1 * ctx.containerOf(sourceType) >> Optional.of(new ContainerView(presence, sourceType))
        1 * ctx.isType(source, MONO) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'the code wraps the value: #name'() {
        def code = strategy.codegen(same).weave(CodeBlock.of('m'), 'item', CodeBlock.of(body))

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        name            | same  | body      | expected
        'the same item' | true  | 'item'    | 'm.singleOptional()'
        'a mapped item' | false | 'item'    | 'm.map(item -> item).singleOptional()'
        'a changed one' | true  | 'g(item)' | 'm.map(item -> g(item)).singleOptional()'
    }
}
