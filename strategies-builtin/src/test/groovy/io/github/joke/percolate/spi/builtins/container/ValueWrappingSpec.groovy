package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.Nullability.NON_NULL
import static io.github.joke.percolate.spi.Nullability.NULLABLE

/** {@link ValueWrapping}: one value into a container. */
@Tag('unit')
class ValueWrappingSpec extends Specification {

    ResolveCtx ctx = Mock()
    Sequence sequence = Mock()
    Presence presence = Mock()
    TypeMirror type = Mock(name: 'container')
    TypeMirror item = Mock(name: 'item')

    @Subject
    ValueWrapping strategy = new ValueWrapping()

    def 'a container target wraps one value'() {
        def target = TypeUse.nonNull(type, TypeUse.nonNull(item))

        when:
        def rules = strategy.rules(Goals.demanding(TypeUse.nullable(type, target.arguments[0])), ctx).toList()

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(presence, target))
        1 * presence.acceptsNull() >> false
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
        IncomingValues inputs = Mock()
        def view = new ContainerView(sequence, TypeUse.nonNull(type, TypeUse.nullable(item)))

        when:
        def rule = strategy.intoSequence(view, ctx)
        def code = rule.codegen.render(inputs)

        then:
        1 * sequence.acceptsNullElements() >> accepts
        1 * inputs.single() >> CodeBlock.of('x')
        1 * sequence.wrap(CodeBlock.of('x'), view.type, ctx) >> CodeBlock.of('wrapped')
        0 * _

        expect:
        rule.label == 'wrap'
        rule.weight == Weights.STEP
        rule.premises == [Premise.from(new TypeUse(item, nullness, []))]
        code.toString() == 'wrapped'

        where:
        accepts | nullness
        true    | NULLABLE
        false   | NON_NULL
    }

    def 'a presence type takes a value of its content nullness'() {
        IncomingValues inputs = Mock()
        def view = new ContainerView(presence, TypeUse.nonNull(type, TypeUse.nonNull(item)))

        when:
        def rule = strategy.intoPresence(view)
        def code = rule.codegen.render(inputs)

        then:
        1 * presence.acceptsNull() >> true
        1 * inputs.single() >> CodeBlock.of('x')
        1 * presence.wrap(CodeBlock.of('x')) >> CodeBlock.of('wrapped')
        0 * _

        expect:
        rule.weight == Weights.STEP
        rule.premises == [Premise.from(TypeUse.nullable(item))]
        code.toString() == 'wrapped'
    }

    def 'a sequence target wraps one element'() {
        def target = TypeUse.nonNull(type, TypeUse.nonNull(item))

        when:
        def rules = strategy.rules(Goals.demanding(target), ctx).toList()

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(sequence, target))
        1 * sequence.acceptsNullElements() >> false
        0 * _

        expect:
        rules*.premises == [[Premise.from(TypeUse.nonNull(item))]]
    }
}
