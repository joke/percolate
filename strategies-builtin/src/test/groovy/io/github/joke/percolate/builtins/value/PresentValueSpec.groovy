package io.github.joke.percolate.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.container.OptionalContainer
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.builtins.test.Rendering
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeKind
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

    static String render(final Rule rule, final String operand, final String body, final boolean sameType = false) {
        Rendering.text(rule.codegen, Rendering.of(operand, Rendering.body(body, sameType)))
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
        def rule = strategy.mapping(source, target, false, ctx).get()

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.empty()
        0 * _

        expect:
        rule.kind == Rule.Kind.PRESENT
        rule.weight == Weights.STEP
        rule.premises == [Premise.source(source), Premise.present(TypeUse.nonNull(value), target)]
        render(rule, 'x', body, same) == expected

        where:
        name               | same  | body   | expected
        'the same value'   | true  | 'v'    | 'x'
        'a converted one'  | false | 'v'    | 'java.util.Optional.ofNullable(x).map(v -> v).orElse(null)'
        'a changed one'    | true  | 'g(v)' | 'java.util.Optional.ofNullable(x).map(v -> g(v)).orElse(null)'
    }

    def 'the present value of equal types is mapped as a value of equal types'() {
        def source = TypeUse.nullable(value)

        when:
        def rule = strategy.mapping(source, source, false, ctx).get()

        then:
        2 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        0 * _

        expect:
        rule.premises == [Premise.source(source), Premise.present(TypeUse.nonNull(value), TypeUse.nonNull(value))]
    }

    def 'a nullable value into an Optional: #name'() {
        def source = TypeUse.nullable(value)
        def target = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), target)

        when:
        def rule = strategy.mapping(source, target, false, ctx).get()

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.containerOf(target) >> Optional.of(view)
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nonNull(wanted)) >> same
        (same ? 1 : 0) * ctx.isAssignable(TypeUse.nonNull(value), TypeUse.nonNull(wanted)) >> true
        (same ? 2 : 0) * ctx.containers() >> []
        (same ? 1 : 0) * ctx.asTypeElement { it.type.is(wanted) } >> Optional.empty()
        (same ? 1 : 0) * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        0 * _

        expect:
        render(rule, 'x', 'v', same) == expected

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
        def rule = strategy.intoNullable(source, inner, to, new ContainerView(new OptionalContainer(), to), false, ctx)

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
                TypeUse.nullable(value), inner, to, new ContainerView(new OptionalContainer(), to), false, ctx)

        then:
        1 * ctx.containerOf(inner) >> Optional.of(optionalView)
        1 * ctx.containerOf(inner) >> Optional.of(optionalView)
        1 * ctx.isSameType(inner, inner) >> true
        1 * ctx.isAssignable(inner, inner) >> true
        2 * ctx.containers() >> []
        2 * ctx.asTypeElement { it.type.is(optional) } >> Optional.empty()
        (1.._) * value.kind >> TypeKind.ARRAY
        0 * _

        expect:
        rule.premises[1] == Premise.present(inner, inner)
        render(rule, 'o', 'v', true) == 'java.util.Optional.ofNullable(o)'
    }

    def 'another presence type takes a container as a value of an Optional of its own'() {
        Presence type = Mock()
        Codegen adopted = Mock()
        Codegen chained = Mock()
        Codegen wrapping = null

        when:
        def code = strategy.wrapContainer(type)

        then:
        1 * type.adopt { it instanceof OptionalContainer } >> adopted
        1 * adopted.after { it instanceof Codegen } >> { Codegen first ->
            wrapping = first
            chained
        }
        0 * _

        expect:
        code.is(chained)
        Rendering.text(wrapping, Rendering.of('o')) == 'java.util.Optional.ofNullable(o)'
    }

    def 'a value that is always present and no container gets no rule'() {
        when:
        def rule = strategy.mapping(TypeUse.nonNull(value), TypeUse.nonNull(wanted), false, ctx)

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
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> same
        (same ? 1 : 0) * ctx.isAssignable(TypeUse.nonNull(value), target) >> true
        (same ? 2 : 0) * ctx.containers() >> []
        (same ? 1 : 0) * ctx.asTypeElement { it.type.is(wanted) } >> Optional.empty()
        (same ? 1 : 0) * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        0 * _

        expect:
        render(rule, 'o', 'v', same) == expected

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
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> same
        (same ? 1 : 0) * ctx.isAssignable(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> true
        (same ? 2 : 0) * ctx.containers() >> []
        (same ? 1 : 0) * ctx.asTypeElement { it.type.is(wanted) } >> Optional.empty()
        (same ? 1 : 0) * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        0 * _

        expect:
        render(rule, 'o', 'v', same) == expected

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
        1 * from.valueOrNull() >> Optional.empty()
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
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> false
        0 * _

        expect:
        rules*.premises == [[Premise.source(optionalOfValue), Premise.present(TypeUse.nonNull(value), target)]]
    }

    def 'a sequence is no presence type, as a source and as a target'() {
        def source = TypeUse.nonNull(value)
        def target = TypeUse.nonNull(wanted)

        when:
        def rule = strategy.mapping(source, target, false, ctx)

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
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> false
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
        1 * type.valueOrNull() >> Optional.empty()
        0 * _

        expect:
        rule.empty
    }

    def 'a container is wrapped as a value of its own: #isContainer'() {
        Presence type = Mock()
        Codegen adopted = Mock()
        Codegen wrapping = Mock()
        PresentValue spy = Spy()

        when:
        def code = spy.wrapped(type, isContainer)

        then:
        (isContainer ? 1 : 0) * spy.wrapContainer(type) >> adopted
        (isContainer ? 0 : 1) * type.ofNullable() >> wrapping
        1 * spy._
        0 * _

        expect:
        code.is(isContainer ? adopted : wrapping)

        where:
        isContainer << [true, false]
    }

    def 'an Optional wraps a container that it takes as a value itself'() {
        def type = new OptionalContainer()

        expect:
        Rendering.text(strategy.wrapContainer(type), Rendering.of('o')) == 'java.util.Optional.ofNullable(o)'
    }

    def 'an Optional gives its value or null to a nullable sequence, which is no presence type'() {
        def target = TypeUse.nullable(wanted)

        when:
        def rule = strategy.mapping(optionalOfValue, target, false, ctx)

        then:
        1 * ctx.containerOf(optionalOfValue) >> Optional.of(optionalView)
        1 * ctx.containerOf(TypeUse.nonNull(wanted)) >> Optional.of(new ContainerView(Mock(Sequence), target))
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> false
        0 * _

        expect:
        rule.get().premises[1] == Premise.present(TypeUse.nonNull(value), target)
    }

    def 'a value of another presence type is mapped and then adopted: #accepts'() {
        Presence from = Mock()
        Codegen read = Mock()
        Codegen mapping = Mock()
        def to = TypeUse.nonNull(optional, TypeUse.nonNull(wanted))
        def view = new ContainerView(new OptionalContainer(), to)

        when:
        def rule = strategy.adopting(optionalOfValue, from, TypeUse.nonNull(value), view, ctx)
        def code = render(rule, 'o', 'v')

        then:
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * from.acceptsNull() >> accepts
        4 * from.valueOrNull() >> Optional.of(read)
        2 * from.asOptional() >> Optional.empty()
        2 * read.form() >> Codegen.Form.EXPRESSION
        1 * from.map() >> mapping
        1 * mapping.render { CodeContext context -> context.value().toString() == 'o' } >> CodeBlock.of('mapped')
        1 * read.render { CodeContext context -> context.value().toString() == 'mapped' } >> CodeBlock.of('read')
        1 * ctx.isSameType(TypeUse.nonNull(value), accepts ? TypeUse.nullable(wanted) : TypeUse.nonNull(wanted)) >> false
        0 * _

        expect:
        rule.premises[1] == Premise.present(TypeUse.nonNull(value), new TypeUse(wanted, nullness, []))
        code == 'java.util.Optional.ofNullable(read)'

        where:
        accepts | nullness
        true    | Nullability.NULLABLE
        false   | Nullability.NON_NULL
    }

    def 'a step passes the value on only if the body gives it back and the mapping is not flat: #name'() {
        CodeContext context = Mock()
        Body body = Mock()
        Codegen passed = Mock()
        Codegen otherwise = Mock()

        when:
        def code = strategy.passOn(context, isFlat, passed, otherwise)

        then:
        1 * context.value() >> CodeBlock.of('o')
        (isFlat ? 0 : 1) * context.body() >> body
        (isFlat ? 0 : 1) * body.identity >> identity
        (passes ? 1 : 0) * passed.render(context) >> CodeBlock.of('passed')
        (passes ? 0 : 1) * otherwise.render(context) >> CodeBlock.of('mapped')
        0 * _

        expect:
        code == CodeBlock.of(passes ? 'passed' : 'mapped')

        where:
        name                   | isFlat | identity | passes
        'the value as it is'   | false  | true     | true
        'a converted value'    | false  | false    | false
        'a flat mapping stays' | true   | true     | false
    }

    def 'the rule states the form of the code that is expected to render: #name'() {
        Codegen passed = Mock()
        Codegen otherwise = Mock()

        when:
        def form = strategy.passingOn(false, isPassed, passed, otherwise).form()

        then:
        (isPassed ? 1 : 0) * passed.form() >> stated
        (isPassed ? 0 : 1) * otherwise.form() >> stated
        0 * _

        expect:
        form == stated

        where:
        name                | isPassed | stated
        'the value as it is'| true     | Codegen.Form.INFERRED
        'the value, typed'  | true     | Codegen.Form.EXPRESSION
        'the other code'    | false    | Codegen.Form.INFERRED
        'the other, typed'  | false    | Codegen.Form.EXPRESSION
    }

    def 'a body is expected to be its variable if the content takes the value as it is: #name'() {
        def from = TypeUse.nonNull(value)
        def to = TypeUse.nonNull(wanted)

        when:
        def kept = strategy.isKept(from, to, ctx)

        then:
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nonNull(wanted)) >> same
        (same ? 1 : 0) * ctx.isAssignable(from, to) >> assignable
        (same && assignable ? 2 : 0) * ctx.containers() >> []
        (same && assignable ? 1 : 0) * ctx.asTypeElement { it.type.is(wanted) } >> Optional.empty()
        (same && assignable ? 1 : 0) * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        0 * _

        expect:
        kept == expected

        where:
        name                 | same  | assignable | expected
        'the same type'      | true  | true       | true
        'a type that unfits' | true  | false      | false
        'a conversion'       | false | true       | false
    }

    def 'a value is passed on if it is kept and the mapping is not flat: #name'() {
        def type = TypeUse.nonNull(value)

        when:
        def passed = strategy.isPassed(isFlat, type, type, ctx)

        then:
        (isFlat ? 0 : 1) * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nonNull(value)) >> same
        (!isFlat && same ? 1 : 0) * ctx.isAssignable(type, type) >> true
        (!isFlat && same ? 2 : 0) * ctx.containers() >> []
        (!isFlat && same ? 2 : 0) * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        0 * _

        expect:
        passed == expected

        where:
        name           | isFlat | same  | expected
        'a kept value' | false  | true  | true
        'a conversion' | false  | false | false
        'flat'         | true   | true  | false
    }

    def 'a content with a part that needs a mapping of its own does not keep the value'() {
        TypeMirror part = Mock()
        def from = TypeUse.nonNull(value, TypeUse.nonNull(part))
        def to = TypeUse.nonNull(value, TypeUse.nonNull(part).withModifiability(Modifiability.UNMODIFIABLE))

        when:
        def kept = strategy.isKept(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> true
        1 * ctx.isAssignable(from, to) >> true
        2 * ctx.containers() >> []
        2 * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        (1.._) * part.kind >> TypeKind.TYPEVAR
        0 * _

        expect:
        !kept
    }

    def 'the rule for the value of a presence type states the form of its read if the value is kept'() {
        Presence type = Mock()
        Codegen read = Mock()
        Codegen mapping = Mock()
        Codegen mapped = Mock()

        when:
        def rule = strategy.valueRule(optionalOfValue, type, TypeUse.nonNull(value), TypeUse.nullable(wanted), read, ctx)

        then:
        1 * type.map() >> mapping
        1 * read.after(mapping) >> mapped
        1 * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nullable(wanted)) >> false
        1 * mapped.form() >> Codegen.Form.INFERRED
        0 * _

        expect:
        rule.codegen.form() == Codegen.Form.INFERRED
    }

    def 'a value is not passed on if a mapping names a method with using: #name'() {
        def target = TypeUse.nonNull(optional, TypeUse.nonNull(value))
        Presence type = Mock()
        Codegen wrapping = Mock()
        Codegen mapping = Mock()
        Codegen mapped = Mock()
        Goal goal = Mock()

        when:
        def rule = strategy.rules(goal, ctx).findFirst().get()
        def form = rule.codegen.form()

        then:
        1 * goal.source() >> Optional.of(TypeUse.nullable(value))
        1 * goal.target() >> target
        1 * goal.using() >> using
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(type, target))
        1 * ctx.containerOf(TypeUse.nonNull(value)) >> Optional.empty()
        1 * type.ofNullable() >> wrapping
        1 * type.map() >> mapping
        1 * mapping.after(wrapping) >> mapped
        (using.present ? 0 : 1) * ctx.isSameType(TypeUse.nonNull(value), TypeUse.nonNull(value)) >> same
        (!using.present && same ? 1 : 0) * ctx.isAssignable(TypeUse.nonNull(value), TypeUse.nonNull(value)) >> true
        (!using.present && same ? 2 : 0) * ctx.containers() >> []
        (!using.present && same ? 2 : 0) * ctx.asTypeElement { it.type.is(value) } >> Optional.empty()
        (passed ? 1 : 0) * wrapping.form() >> Codegen.Form.INFERRED
        (passed ? 0 : 1) * mapped.form() >> Codegen.Form.EXPRESSION
        0 * _

        expect:
        form == (passed ? Codegen.Form.INFERRED : Codegen.Form.EXPRESSION)

        where:
        name                | using               | same  | passed
        'a kept value'      | Optional.empty()    | true  | true
        'a converted value' | Optional.empty()    | false | false
        'a pinned method'   | Optional.of('conv') | true  | false
    }
}
