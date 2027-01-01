package io.github.joke.percolate.reactorblocking

import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.reactorblocking.test.Rendering
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link BlockingMono}: the value of a Mono into an Optional or a nullable target. */
@Tag('unit')
class BlockingMonoSpec extends Specification {

    static final String MONO = 'reactor.core.publisher.Mono'

    ResolveCtx ctx = Mock()
    Goal goal = Mock()
    Presence presence = Mock()
    TypeMirror mono = Mock(name: 'mono')
    TypeMirror optional = Mock(name: 'optional')
    TypeMirror item = Mock(name: 'item')
    TypeMirror other = Mock(name: 'other')

    @Subject
    BlockingMono strategy = new BlockingMono()

    def sourceType = TypeUse.nonNull(mono, TypeUse.nonNull(item))
    def monoView = new ContainerView(presence, sourceType)
    def optionalType = TypeUse.nonNull(optional, TypeUse.nonNull(other))

    def 'a Mono gives an Optional of its value'() {
        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> optionalType
        1 * ctx.isType({ it.type.is(optional) }, MONO) >> false
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.containerOf(sourceType) >> Optional.of(monoView)
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> true
        1 * ctx.containerOf(optionalType) >> Optional.of(new ContainerView(presence, optionalType))
        1 * ctx.isType({ it.type.is(optional) }, 'java.util.Optional') >> true
        1 * ctx.containerOf(TypeUse.nonNull(item)) >> Optional.empty()
        0 * _

        expect:
        verifyAll((Rule) rules.first()) {
            kind == Rule.Kind.PRESENT
            label == 'block'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.present(TypeUse.nonNull(item), TypeUse.nonNull(other))]
            Rendering.text(codegen, Rendering.of('m', Rendering.body('item', true))) == 'm.blockOptional()'
        }
    }

    def 'a Mono of a presence value is flattened into an Optional of a plain value'() {
        def inner = TypeUse.nonNull(optional, TypeUse.nonNull(item))
        def monoOfOptional = new ContainerView(presence, TypeUse.nonNull(mono, inner))
        def view = new ContainerView(presence, optionalType)

        when:
        def rule = strategy.optionalRule(monoOfOptional, view, ctx)

        then:
        1 * ctx.containerOf(inner) >> Optional.of(new ContainerView(presence, inner))
        1 * ctx.containerOf(TypeUse.nonNull(other)) >> Optional.empty()
        0 * _

        expect:
        rule.premises == [Premise.source(monoOfOptional.type), Premise.present(inner, optionalType)]
        Rendering.text(rule.codegen, Rendering.of('m', Rendering.body('g(item)'))) ==
                'm.blockOptional().flatMap(item -> g(item))'
    }

    def 'an Optional of presence values keeps the value of the Mono'() {
        def inner = TypeUse.nonNull(optional, TypeUse.nonNull(item))
        def monoOfOptional = new ContainerView(presence, TypeUse.nonNull(mono, inner))
        def view = new ContainerView(presence, TypeUse.nonNull(optional, inner))

        when:
        def rule = strategy.optionalRule(monoOfOptional, view, ctx)

        then:
        2 * ctx.containerOf(inner) >> Optional.of(new ContainerView(presence, inner))
        0 * _

        expect:
        rule.premises == [Premise.source(monoOfOptional.type), Premise.present(inner, inner)]
    }

    def 'a sequence is no presence value'() {
        def type = TypeUse.nonNull(item)

        when:
        def result = strategy.isPresence(type, ctx)

        then:
        1 * ctx.containerOf(type) >> Optional.of(new ContainerView(Mock(Sequence), type))
        0 * _

        expect:
        !result
    }

    def 'a nullable target takes the value or null'() {
        def target = TypeUse.nullable(other)

        when:
        def rule = strategy.ruleFor(monoView, target, ctx)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(other)) >> Optional.empty()
        0 * _

        expect:
        rule.get().premises == [Premise.source(sourceType), Premise.present(TypeUse.nonNull(item), target)]
        Rendering.text(rule.get().codegen, Rendering.of('m', Rendering.body('item', true))) == 'm.block()'
    }

    def 'a nullable container that is no Optional takes the value itself'() {
        def target = TypeUse.nullable(optional, TypeUse.nonNull(other))

        when:
        def rule = strategy.ruleFor(monoView, target, ctx)

        then:
        1 * ctx.containerOf(optionalType) >> Optional.of(new ContainerView(presence, optionalType))
        1 * ctx.isType({ it.type.is(optional) }, 'java.util.Optional') >> false
        0 * _

        expect:
        rule.get().premises == [Premise.source(sourceType), Premise.present(TypeUse.nonNull(item), target)]
        Rendering.text(rule.get().codegen, Rendering.of('m', Rendering.body('item', true))) == 'm.block()'
    }

    def 'a source that is no Mono gets no rule'() {
        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> optionalType
        1 * ctx.isType({ it.type.is(optional) }, MONO) >> false
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.containerOf(sourceType) >> Optional.of(monoView)
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a target that is always present gets no rule'() {
        when:
        def rule = strategy.ruleFor(monoView, TypeUse.nonNull(other), ctx)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(other)) >> Optional.empty()
        0 * _

        expect:
        rule.empty
    }

    def 'a Mono target and a source that can be absent get no rule'() {
        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> sourceType
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> isMono
        (isMono ? 0 : 1) * goal.source() >> Optional.of(TypeUse.nullable(mono))
        0 * _

        expect:
        rules.empty

        where:
        isMono << [true, false]
    }

    def 'the code of an Optional: #name'() {
        expect:
        Rendering.text(strategy.intoOptional(), Rendering.of('m', Rendering.body(body, same))) == expected

        where:
        name             | same  | body      | expected
        'the same value' | true  | 'item'    | 'm.blockOptional()'
        'a mapped value' | false | 'item'    | 'm.blockOptional().map(item -> item)'
        'a changed one'  | true  | 'g(item)' | 'm.blockOptional().map(item -> g(item))'
    }

    def 'the code of a nullable value: #name'() {
        expect:
        Rendering.text(strategy.intoNullable(), Rendering.of('m', Rendering.body(body, same))) == expected

        where:
        name             | same  | body      | expected
        'the same value' | true  | 'item'    | 'm.block()'
        'a mapped value' | false | 'item'    | 'm.blockOptional().map(item -> item).orElse(null)'
        'a changed one'  | true  | 'g(item)' | 'm.blockOptional().map(item -> g(item)).orElse(null)'
    }
}
