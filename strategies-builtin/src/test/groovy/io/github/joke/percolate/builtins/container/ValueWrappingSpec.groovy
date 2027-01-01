package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.type.Nullability.NON_NULL
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE

/** {@link ValueWrapping}: one value into a container. */
@Tag('unit')
class ValueWrappingSpec extends Specification {

    ResolveCtx ctx = Mock()
    Sequence sequence = Mock()
    Presence presence = Mock()
    TypeMirror type = Mock(name: 'container')
    TypeMirror item = Mock(name: 'item')
    Codegen wrapping = Mock()

    @Subject
    ValueWrapping strategy = new ValueWrapping()

    def 'a container target wraps one value'() {
        def target = TypeUse.nonNull(type, TypeUse.nonNull(item))

        when:
        def rules = strategy.rules(Goals.demanding(TypeUse.nullable(type, target.arguments[0])), ctx).toList()

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(presence, target))
        1 * presence.acceptsNull() >> false
        1 * presence.wrap() >> wrapping
        0 * _

        expect:
        rules*.kind == [Rule.Kind.WRAP]
        rules[0].premises == [Premise.from(TypeUse.nonNull(item))]
    }

    def 'a target that is no container gets no rule'() {
        def target = TypeUse.nonNull(type)

        when:
        def rules = strategy.rules(Goals.demanding(target), ctx).toList()

        then:
        1 * ctx.containerOf(target) >> Optional.empty()
        0 * _

        expect:
        rules.empty
    }

    def 'a sequence takes an element as nullable as it accepts it: #accepts'() {
        def view = new ContainerView(sequence, TypeUse.nonNull(type, TypeUse.nullable(item)))

        when:
        def rule = strategy.intoSequence(view, ctx)

        then:
        1 * sequence.acceptsNullElements() >> accepts
        1 * sequence.wrap(view.type, ctx) >> wrapping
        0 * _

        expect:
        rule.label == 'wrap'
        rule.weight == Weights.STEP
        rule.premises == [Premise.from(new TypeUse(item, nullness, []))]
        rule.codegen.is(wrapping)

        where:
        accepts | nullness
        true    | NULLABLE
        false   | NON_NULL
    }

    def 'a presence type takes a value of its content nullness'() {
        def view = new ContainerView(presence, TypeUse.nonNull(type, TypeUse.nonNull(item)))

        when:
        def rule = strategy.intoPresence(view)

        then:
        1 * presence.acceptsNull() >> true
        1 * presence.wrap() >> wrapping
        0 * _

        expect:
        rule.weight == Weights.STEP
        rule.premises == [Premise.from(TypeUse.nullable(item))]
        rule.codegen.is(wrapping)
    }

    def 'a sequence target wraps one element'() {
        def target = TypeUse.nonNull(type, TypeUse.nonNull(item))

        when:
        def rules = strategy.rules(Goals.demanding(target), ctx).toList()

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(sequence, target))
        1 * sequence.acceptsNullElements() >> false
        1 * sequence.wrap(target, ctx) >> wrapping
        0 * _

        expect:
        rules*.premises == [[Premise.from(TypeUse.nonNull(item))]]
    }
}
