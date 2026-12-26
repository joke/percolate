package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ScopeCodegen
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
        1 * type.adopt({ it instanceof OptionalContainer }, { it.toString() == 'java.util.Optional.ofNullable(o)' })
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
}
