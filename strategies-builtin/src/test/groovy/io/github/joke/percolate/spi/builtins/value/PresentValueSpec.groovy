package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.container.OptionalContainer
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link PresentValue}: the present value of a source that can be absent. */
@Tag('unit')
class PresentValueSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror value = Mock(name: 'value')
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror optional = Mock(name: 'optional')

    @Subject
    PresentValue strategy = new PresentValue()

    def optionalOfValue = TypeUse.nonNull(optional, TypeUse.nonNull(value))
    def optionalView = new ContainerView(new OptionalContainer(), optionalOfValue)

    static String render(final Rule rule, final String operand, final String body) {
        CodeBlock.of('$L\n', ((ScopeCodegen) rule.codegen).weave(CodeBlock.of(operand), 'v', CodeBlock.of(body)))
                .toString().trim()
    }

    def 'a goal without a source gets no rule'() {
        when:
        def rules = strategy.rules(Goals.demanding(TypeUse.nullable(wanted)), ctx).toList()

        then:
        0 * _

        expect:
        rules.empty
    }

    def 'a nullable value into a nullable target keeps null: #name'() {
        def source = TypeUse.nullable(value)
        def target = TypeUse.nullable(wanted)

        when:
        def rule = strategy.mapping(source, target, ctx).get()

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.empty()
        1 * ctx.isSameType(value, wanted) >> same
        0 * _

        expect:
        rule.kind == Rule.Kind.PRESENT
        rule.weight == Weights.STEP
        rule.premises == [Premise.source(source), Premise.present(TypeUse.nonNull(value), target)]
        render(rule, 'x', body) == expected

        where:
        name               | same  | body   | expected
        'the same value'   | true  | 'v'    | 'x'
        'a converted one'  | false | 'v'    | 'java.util.Optional.ofNullable(x).map(v -> v).orElse(null)'
        'a changed one'    | true  | 'g(v)' | 'java.util.Optional.ofNullable(x).map(v -> g(v)).orElse(null)'
    }

    def 'the present value of equal types is mapped as a value of equal types'() {
        def source = TypeUse.nullable(value)

        when:
        def rule = strategy.mapping(source, source, ctx).get()

        then:
        2 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.isSameType(value, value) >> true
        0 * _

        expect:
        rule.premises == [Premise.source(source), Premise.present(TypeUse.nonNull(value), TypeUse.nonNull(value))]
    }

    def 'a nullable value into an Optional: #name'() {
        def source = TypeUse.nullable(value)
        def target = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), target)

        when:
        def rule = strategy.mapping(source, target, ctx).get()

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.containerOf(target) >> Optional.of(view)
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.isSameType(value, wanted) >> same
        0 * _

        expect:
        render(rule, 'x', 'v') == expected

        where:
        name              | same  | expected
        'the same value'  | true  | 'java.util.Optional.ofNullable(x)'
        'a converted one' | false | 'java.util.Optional.ofNullable(x).map(v -> v)'
    }

    def 'a nullable Optional is flattened into an Optional'() {
        def inner = TypeUse.nonNull(optional, TypeUse.nonNull(value))
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def source = TypeUse.nullable(optional, TypeUse.nonNull(value))

        when:
        def rule = strategy.intoNullable(source, inner, to, new ContainerView(new OptionalContainer(), to), ctx)

        then:
        1 * ctx.containerOf(inner) >> Optional.of(optionalView)
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.empty()
        0 * _

        expect:
        rule.premises[1] == Premise.present(inner, to)
        render(rule, 'o', 'v') == 'java.util.Optional.ofNullable(o).flatMap(v -> v)'
    }

    def 'a nullable Optional stays an element of an Optional of Optionals'() {
        def inner = TypeUse.nonNull(optional, TypeUse.nonNull(value))
        def to = TypeUse.nonNull(wanted, inner)

        when:
        def rule = strategy.intoNullable(
                TypeUse.nullable(value), inner, to, new ContainerView(new OptionalContainer(), to), ctx)

        then:
        1 * ctx.containerOf(inner) >> Optional.of(optionalView)
        1 * ctx.containerOf(inner) >> Optional.of(optionalView)
        1 * ctx.isSameType(optional, optional) >> true
        0 * _

        expect:
        rule.premises[1] == Premise.present(inner, inner)
        render(rule, 'o', 'v') == 'java.util.Optional.ofNullable(o)'
    }

    def 'another presence type takes a container as a value of an Optional of its own'() {
        Presence type = Mock()

        when:
        def code = strategy.wrapContainer(type, CodeBlock.of('o'))

        then:
        1 * type.adopt({ it instanceof OptionalContainer }) { it.toString() == 'java.util.Optional.ofNullable(o)' }
                >> CodeBlock.of('adopted')
        0 * _

        expect:
        code.toString() == 'adopted'
    }

    def 'a value that is always present and no container gets no rule'() {
        when:
        def rule = strategy.mapping(TypeUse.nonNull(value), TypeUse.nonNull(wanted), ctx)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.empty()
        0 * _

        expect:
        rule.empty
    }

    def 'the value of an Optional into a nullable target: #name'() {
        def target = TypeUse.nullable(wanted)

        when:
        def rule = strategy.ofPresence(optionalOfValue, optionalView, target, Optional.empty(), ctx).get()

        then:
        1 * ctx.isSameType(value, wanted) >> same
        0 * _

        expect:
        render(rule, 'o', 'v') == expected

        where:
        name              | same  | expected
        'the same value'  | true  | 'o.orElse(null)'
        'a converted one' | false | 'o.map(v -> v).orElse(null)'
    }

    def 'a target that is neither nullable nor a presence type does not take an Optional'() {
        when:
        def rule = strategy.ofPresence(
                optionalOfValue, optionalView, TypeUse.nonNull(wanted), Optional.empty(), ctx)

        then:
        0 * _

        expect:
        rule.empty
    }

    def 'an Optional into an Optional maps the value: #name'() {
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), to)

        when:
        def rule = strategy.intoPresence(
                optionalOfValue, new OptionalContainer(), TypeUse.nonNull(value), view, ctx).get()

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.isSameType(value, wanted) >> same
        0 * _

        expect:
        render(rule, 'o', 'v') == expected

        where:
        name              | same  | expected
        'the same value'  | true  | 'o'
        'a converted one' | false | 'o.map(v -> v)'
    }

    def 'an Optional of an Optional is flattened'() {
        def inner = TypeUse.nonNull(optional, TypeUse.nonNull(value))
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), to)

        when:
        def rule = strategy.intoPresence(
                TypeUse.nonNull(optional, inner), new OptionalContainer(), inner, view, ctx).get()

        then:
        1 * ctx.containerOf(inner) >> Optional.of(optionalView)
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.empty()
        0 * _

        expect:
        rule.premises[1] == Premise.present(inner, to)
        render(rule, 'o', 'v') == 'o.flatMap(v -> v)'
    }

    def 'another presence type needs a value that can be read'() {
        Presence from = Mock()
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), to)

        when:
        def rule = strategy.intoPresence(optionalOfValue, from, TypeUse.nonNull(value), view, ctx)

        then:
        1 * from.valueOrNull(CodeBlock.of('')) >> Optional.empty()
        0 * _

        expect:
        rule.empty
    }

    def 'the value of an Optional source is offered for a goal with a source'() {
        def target = TypeUse.nullable(wanted)

        when:
        def rules = strategy.rules(Goals.demanding(target, optionalOfValue), ctx).toList()

        then:
        1 * ctx.containerOf(optionalOfValue) >> Optional.of(optionalView)
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.empty()
        1 * ctx.isSameType(value, wanted) >> true
        0 * _

        expect:
        rules*.premises == [[Premise.source(optionalOfValue), Premise.present(TypeUse.nonNull(value), target)]]
    }

    def 'a sequence is no presence type, as a source and as a target'() {
        def source = TypeUse.nonNull(value)
        def target = TypeUse.nonNull(wanted)

        when:
        def rule = strategy.mapping(source, target, ctx)

        then:
        1 * ctx.containerOf(source) >> Optional.of(new ContainerView(Mock(Sequence), source))
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(Mock(Sequence), target))
        0 * _

        expect:
        rule.empty
    }

    def 'a value that is a sequence is not a presence value'() {
        def type = TypeUse.nonNull(value)

        when:
        def presence = strategy.isPresence(type, ctx)

        then:
        1 * ctx.containerOf(type) >> Optional.of(new ContainerView(Mock(Sequence), type))
        0 * _

        expect:
        !presence
    }

    def 'an Optional source reaches an Optional target by the value that can be present'() {
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), TypeUse.nonNull(optional, TypeUse.nullable(value)))

        when:
        def rule = strategy.ofPresence(optionalOfValue, view, to, Optional.of(new ContainerView(new OptionalContainer(), to)), ctx)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.isSameType(value, wanted) >> false
        0 * _

        expect:
        rule.get().premises[1] == Premise.present(TypeUse.nonNull(value), TypeUse.nullable(wanted))
    }

    def 'a presence type without a readable value gives no value to a nullable target'() {
        Presence type = Mock()

        when:
        def rule = strategy.intoValue(
                optionalOfValue, type, TypeUse.nonNull(value), TypeUse.nullable(wanted), ctx)

        then:
        1 * type.valueOrNull(CodeBlock.of('')) >> Optional.empty()
        0 * _

        expect:
        rule.empty
    }

    def 'a container is wrapped as a value of its own: #isContainer'() {
        Presence type = Mock()

        when:
        def code = strategy.wrapped(type, isContainer, CodeBlock.of('o'))

        then:
        (isContainer ? 1 : 0) * type.adopt({ it instanceof OptionalContainer }) { it instanceof CodeBlock }
                >> CodeBlock.of('adopted')
        (isContainer ? 0 : 1) * type.ofNullable(CodeBlock.of('o')) >> CodeBlock.of('wrapped')
        0 * _

        expect:
        code.toString() == expected

        where:
        isContainer | expected
        true        | 'adopted'
        false       | 'wrapped'
    }

    def 'another presence type is adopted only if its value can be read: #readable'() {
        Presence from = Mock()

        when:
        def adoptable = strategy.isAdoptable(from, new OptionalContainer())

        then:
        1 * from.valueOrNull(CodeBlock.of('')) >> readable
        0 * _

        expect:
        adoptable == readable.present

        where:
        readable << [Optional.of(CodeBlock.of('r')), Optional.empty()]
    }

    def 'the same presence type is adopted without a question'() {
        Presence type = Mock()

        when:
        def adoptable = strategy.isAdoptable(type, type)

        then:
        0 * _

        expect:
        adoptable
    }

    def 'an Optional gives its value or null to a nullable sequence, which is no presence type'() {
        def target = TypeUse.nullable(wanted)

        when:
        def rule = strategy.mapping(optionalOfValue, target, ctx)

        then:
        1 * ctx.containerOf(optionalOfValue) >> Optional.of(optionalView)
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.of(new ContainerView(Mock(Sequence), target))
        1 * ctx.isSameType(value, wanted) >> false
        0 * _

        expect:
        rule.get().premises[1] == Premise.present(TypeUse.nonNull(value), target)
    }

    def 'a value of another presence type is mapped and then adopted: #accepts'() {
        Presence from = Mock()
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), to)

        when:
        def rule = strategy.adopting(optionalOfValue, from, TypeUse.nonNull(value), view, ctx)
        def code = render(rule, 'o', 'v')

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * from.acceptsNull() >> accepts
        1 * ctx.isSameType(value, wanted) >> false
        1 * from.map(CodeBlock.of('o'), 'v', CodeBlock.of('v')) >> CodeBlock.of('mapped')
        1 * from.valueOrNull(CodeBlock.of('mapped')) >> Optional.of(CodeBlock.of('read'))
        0 * _

        expect:
        rule.premises[1] == Premise.present(TypeUse.nonNull(value), new TypeUse(wanted, nullness, []))
        code == 'java.util.Optional.ofNullable(read)'

        where:
        accepts | nullness
        true    | Nullability.NULLABLE
        false   | Nullability.NON_NULL
    }

    def 'a flattened value of another presence type is adopted before the mapping'() {
        def from = new OptionalContainer()
        Presence to = Mock()

        when:
        def code = strategy.adoptedMapping(from, to, true, CodeBlock.of('o'), 'v', CodeBlock.of('g(v)'))

        then:
        1 * to.adopt(from, CodeBlock.of('o')) >> CodeBlock.of('adopted')
        1 * to.flatMap(CodeBlock.of('adopted'), 'v', CodeBlock.of('g(v)')) >> CodeBlock.of('flat')
        0 * _

        expect:
        code.toString() == 'flat'
    }
}
