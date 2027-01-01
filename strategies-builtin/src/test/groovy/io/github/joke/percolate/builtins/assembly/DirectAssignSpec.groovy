package io.github.joke.percolate.builtins.assembly

import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.code.Codegen
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link DirectAssign} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the strategy asks the seam only if percolate copies the target and
 * if the source is a subtype; the target {@link TypeMirror} is an opaque, never-interrogated token.
 */
@Tag('unit')
class DirectAssignSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()
    TypeMirror sourceType = Mock()

    def 'the source itself is used as the target at no cost'() {
        def goal = Goals.demanding(TypeUse.nonNull(target), TypeUse.nonNull(sourceType))

        when:
        def rules = new DirectAssign().rules(goal, ctx).toList()

        then:
        1 * ctx.isAssignable(TypeUse.nonNull(sourceType), TypeUse.nonNull(target)) >> true
        2 * ctx.containers() >> []
        1 * ctx.asTypeElement { it.type.is(target) } >> Optional.empty()
        1 * ctx.asTypeElement { it.type.is(sourceType) } >> Optional.empty()
        0 * _

        expect:
        verifyAll(rules[0]) {
            kind == Rule.Kind.USE
            label == 'assign'
            weight == Weights.NOOP
            premises == [Premise.source(TypeUse.nonNull(target))]
            codegen.render(singleInput(CodeBlock.of('x'))).toString() == 'x'
        }
    }

    def 'a source that Java does not accept there is not used'() {
        def goal = Goals.demanding(TypeUse.nonNull(target), TypeUse.nullable(sourceType))

        when:
        def rules = new DirectAssign().rules(goal, ctx).toList()

        then:
        1 * ctx.isAssignable(TypeUse.nullable(sourceType), TypeUse.nonNull(target)) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a goal without a source gets no rule'() {
        when:
        def rules = new DirectAssign().rules(Goals.forTarget(target), ctx).toList()

        then:
        0 * _

        expect:
        rules.empty
    }

    def 'a container that percolate copies is never passed on: the #side'() {
        Sequence sequence = Mock()
        def copied = side == 'target' ? target : sourceType

        when:
        def usable = new DirectAssign()
                .isUsable(TypeUse.nonNull(sourceType), TypeUse.nonNull(target), ctx)

        then:
        1 * ctx.isAssignable(TypeUse.nonNull(sourceType), TypeUse.nonNull(target)) >> true
        _ * ctx.containers() >> [sequence]
        _ * ctx.isContainer({ it.type.is(target) || it.type.is(sourceType) }, sequence) >> { args -> args[0].type.is(copied) }
        1 * sequence.copy(TypeUse.nonNull(target), ctx) >> Optional.of(Mock(Codegen))
        _ * ctx.asTypeElement { it.type.is(target) || it.type.is(sourceType) } >> Optional.empty()
        0 * _

        expect:
        !usable

        where:
        side << ['target', 'source']
    }

    def 'a source that never changes is used although percolate copies its type'() {
        def marked = TypeUse.nonNull(target)
                .withModifiability(io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE)
        javax.lang.model.element.TypeElement list = Mock()
        javax.lang.model.element.Name name = Mock()

        when:
        def usable = new DirectAssign().isUsable(marked, marked, ctx)

        then:
        1 * ctx.isAssignable(marked, marked) >> true
        1 * ctx.asTypeElement { it.type.is(target) } >> Optional.of(list)
        1 * list.qualifiedName >> name
        1 * name.toString() >> 'java.util.List'
        0 * _

        expect:
        usable
    }

    private static io.github.joke.percolate.spi.code.CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as io.github.joke.percolate.spi.code.CodeContext
    }
}
