package io.github.joke.percolate.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Answer
import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.conversion.TextForm
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream
import javax.lang.model.type.PrimitiveType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link NullnessCrossing} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the refusal and the coalesce over-emission are driven entirely by stubbed seam
 * questions over opaque {@link TypeMirror} tokens; the literals come from a
 * mocked {@link io.github.joke.percolate.spi.conversion.TextForm}. No javac.
 */
@Tag('unit')
class NullnessCrossingSpec extends Specification {

    ResolveCtx ctx = Mock()
    NullnessCrossing crossing = new NullnessCrossing()

    def 'without a default there is no rule, and percolate explains an absent source itself'() {
        when:
        def offers = crossing.rules(
                Goals.demanding(TypeUse.nonNull(Mock(TypeMirror)), TypeUse.nullable(Mock(TypeMirror))), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    def 'a literal default is over the argument of the target, from a nullable value and from an Optional'() {
        TypeMirror type = Mock()
        TypeMirror optionalOfType = Mock()

        when:
        def rules = crossing.literalDefaults(
                TypeUse.nonNull(type), CodeBlock.of('$S', 'x'), defaultInput(), ctx).toList()
        def nullable = rules[0].codegen.render(singleInput(CodeBlock.of('src'))).toString()
        def optional = CodeBlock.of('$L\n', rules[1].codegen.render(singleInput(CodeBlock.of('box')))).toString()

        then:
        1 * ctx.typeNamed('java.util.Optional', TypeUse.nonNull(type)) >>
                Optional.of(TypeUse.nonNull(optionalOfType, TypeUse.nonNull(type)))
        0 * _

        expect:
        rules*.label == ['coalesce', 'coalesce']
        rules*.weight == [Weights.TIE_BREAK, Weights.NOOP]
        rules*.premises*.first()*.name == [Goal.ARGUMENT, Goal.ARGUMENT]
        rules[0].premises[0].type == TypeUse.nullable(type)
        rules[1].premises[0].type == TypeUse.nonNull(optionalOfType, TypeUse.nonNull(type))
        rules*.consumed == [[defaultInput()] as Set, [defaultInput()] as Set]
        nullable == 'java.util.Objects.requireNonNullElse(src, "x")'
        optional == 'box.orElse("x")\n'
    }

    def 'a type without literals gets its value from the text, which is a premise of its own'() {
        TypeMirror type = Mock()
        TypeMirror string = Mock()

        when:
        def rules = crossing.textDefaults(TypeUse.nonNull(type), 'x', defaultInput(), ctx).toList()
        def code = rules[0].codegen.render(byNameInput((Goal.ARGUMENT): CodeBlock.of('a'), fallback: CodeBlock.of('f')))

        then:
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(string))
        1 * ctx.typeNamed('java.util.Optional', TypeUse.nonNull(type)) >> Optional.empty()
        0 * _

        expect:
        rules.size() == 1
        rules[0].premises*.kind == [Premise.Kind.MEMBER, Premise.Kind.TEXT]
        rules[0].premises[1].key == 'x'
        rules[0].premises[1].inLambda
        code.toString() == 'java.util.Objects.requireNonNullElseGet(a, () -> f)'
    }

    def 'a text that is no literal of the form refuses the whole demand'() {
        TypeMirror type = Mock()
        TextForm form = Mock()

        when:
        def offers = crossing.rules(Goals.crossing(type, 'abc'), ctx).toList()

        then:
        _ * type.kind
        1 * ctx.containerOf { it.type.is(type) } >> Optional.empty()
        1 * ctx.simpleName(TypeUse.nonNull(type)) >> 'Integer'
        1 * ctx.isPrimitive(TypeUse.nonNull(type)) >> false
        1 * ctx.textForm(TypeUse.nonNull(type)) >> Optional.of(form)
        1 * form.literal('abc', TypeUse.nonNull(type), ctx) >> Optional.empty()
        0 * _

        expect:
        offers*.class == [Refusal]
        offers[0].subject.is(Subjects.none())
        offers[0].reason.apply(null) == Optional.of("cannot coerce 'abc' to Integer")
    }

    def 'a type that is neither primitive with a form nor a reference refuses the default'() {
        TypeMirror type = Mock()

        when:
        def offers = crossing.defaults(TypeUse.nonNull(type), 'x', defaultInput(), ctx).toList()

        then:
        _ * type.kind
        1 * ctx.simpleName(TypeUse.nonNull(type)) >> 'T'
        1 * ctx.isPrimitive(TypeUse.nonNull(type)) >> false
        1 * ctx.textForm(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.isReferenceType(TypeUse.nonNull(type)) >> false
        0 * _

        expect:
        offers*.class == [Refusal]
        !offers[0].fallback
    }

    def 'coalesceRule builds a rule that builds, and consumes the declared default'() {
        def premise = Premise.member(Goal.ARGUMENT, TypeUse.nullable(Mock(TypeMirror)))
        Codegen codegen = { inputs -> CodeBlock.of('x') }

        when:
        def rule = crossing.coalesceRule(Weights.TIE_BREAK, codegen, defaultInput(), premise)

        then:
        0 * _

        expect:
        rule.kind == Rule.Kind.BUILD
        rule.label == 'coalesce'
        rule.weight == Weights.TIE_BREAK
        rule.premises == [premise]
        rule.consumed == [defaultInput()] as Set
    }

    def 'optionalOf is empty when Optional itself is not resolvable'() {
        TypeMirror stringType = Mock()

        when:
        def optional = crossing.optionalOf(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.typeNamed('java.util.Optional', TypeUse.nonNull(stringType)) >> Optional.empty()
        0 * _

        expect:
        optional.empty
    }

    def 'optionalOf wraps an element in Optional'() {
        TypeMirror stringType = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def optional = crossing.optionalOf(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.typeNamed('java.util.Optional', TypeUse.nonNull(stringType)) >>
                Optional.of(TypeUse.nonNull(optionalOfString, TypeUse.nonNull(stringType)))
        0 * _

        expect:
        optional.get() == TypeUse.nonNull(optionalOfString, TypeUse.nonNull(stringType))
    }

    def 'a nullable target of a type without literals gets a value from the text or from an Optional'() {
        TypeMirror type = Mock()
        TypeMirror string = Mock()
        TypeMirror optionalOfType = Mock()

        when:
        def offers = crossing.rules(Goals.crossing(type, 'x', Nullability.NULLABLE), ctx).toList()
        def code = offers[1].codegen.render(byNameInput((Goal.ARGUMENT): CodeBlock.of('a'), fallback: CodeBlock.of('f')))

        then:
        _ * type.kind >> TypeKind.NONE
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.simpleName(TypeUse.nonNull(type)) >> 'T'
        1 * ctx.isPrimitive(TypeUse.nonNull(type)) >> false
        1 * ctx.textForm(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.isReferenceType(TypeUse.nonNull(type)) >> true
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(string))
        1 * ctx.typeNamed('java.util.Optional', TypeUse.nonNull(type)) >>
                Optional.of(TypeUse.nonNull(optionalOfType, TypeUse.nonNull(type)))
        0 * _

        expect:
        offers*.class.last() == Refusal
        offers.last().fallback
        offers.take(2)*.weight == [Weights.TIE_BREAK, Weights.NOOP]
        offers[0].premises[0].type == TypeUse.nullable(type)
        offers[0].premises[1].type == TypeUse.nonNull(type)
        offers[1].premises[0].type == TypeUse.nonNull(optionalOfType, TypeUse.nonNull(type))
        offers[1].premises[1].key == 'x'
        CodeBlock.of('$L\n', code).toString() == 'a.orElseGet(() -> f)\n'
    }

    def 'a primitive target gets its literal for its wrapper type'() {
        PrimitiveType type = Mock()
        TypeMirror boxed = Mock()
        TextForm form = Mock()

        when:
        def offers = crossing.defaults(TypeUse.nonNull(type), '5', defaultInput(), ctx).toList()

        then:
        _ * type.kind >> TypeKind.INT
        _ * boxed.kind >> TypeKind.DECLARED
        1 * ctx.simpleName(TypeUse.nonNull(type)) >> 'int'
        1 * ctx.isPrimitive(TypeUse.nonNull(type)) >> true
        1 * ctx.boxed(TypeUse.nonNull(type)) >> TypeUse.nonNull(boxed)
        1 * ctx.textForm(TypeUse.nonNull(type)) >> Optional.of(form)
        1 * form.literal('5', TypeUse.nonNull(type), ctx) >> Optional.of(CodeBlock.of('5'))
        1 * ctx.typeNamed('java.util.Optional', TypeUse.nonNull(boxed)) >> Optional.empty()
        0 * _

        expect:
        offers*.label == ['coalesce']
        offers[0].premises[0].type == TypeUse.nullable(boxed)
    }

    def 'a presence type that cannot give a value if empty refuses the default'() {
        Presence presence = Mock()
        TypeMirror type = Mock()
        def target = TypeUse.nonNull(type, TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def answers = crossing.contentDefaults(target, new ContainerView(presence, target), 'd', defaultInput(), ctx).toList()

        then:
        1 * presence.withDefault { it instanceof Codegen } >> Optional.empty()
        1 * ctx.simpleName(target) >> 'Latch'
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Refusal
        answers[0].subject.is(Subjects.none())
        answers[0].correction.apply(null) == Optional.of('Remove the defaultValue')
    }

    def 'a literal default of a presence type is its content, from the container of the source'() {
        Presence presence = Mock()
        Codegen filled = Mock()
        def argument = Premise.member(Goal.ARGUMENT, TypeUse.nullable(Mock(TypeMirror)))
        NullnessCrossing strategy = Spy()

        when:
        def rules = strategy.literalContent(presence, argument, CodeBlock.of('7'), defaultInput()).toList()

        then:
        1 * strategy.filled(presence) { Codegen value -> value.render(null) == CodeBlock.of('7') } >> filled
        1 * strategy.coalesceRule(Weights.TIE_BREAK, filled, defaultInput(), argument) >> { callRealMethod() }
        1 * strategy._
        0 * _

        expect:
        rules.size() == 1
        rules[0].weight == Weights.TIE_BREAK
        rules[0].premises == [argument]
        rules[0].codegen.is(filled)
    }

    def 'a text default of a presence type converts the text to its content'() {
        Presence presence = Mock()
        Codegen filled = Mock()
        TypeMirror string = Mock()
        def content = TypeUse.nonNull(Mock(TypeMirror))
        def argument = Premise.member(Goal.ARGUMENT, TypeUse.nullable(Mock(TypeMirror)))
        NullnessCrossing strategy = Spy()

        when:
        def rules = strategy.textContent(presence, argument, content, 'x', defaultInput(), ctx).toList()

        then:
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(string))
        1 * strategy.filled(presence) {
            Codegen value -> value.render(byNameInput(fallback: CodeBlock.of('f'))) == CodeBlock.of('f')
        } >> filled
        1 * strategy.coalesceRule(Weights.TIE_BREAK, filled, defaultInput(), argument) { it.type == content } >> {
            callRealMethod()
        }
        1 * strategy._
        0 * _

        expect:
        rules[0].premises[0] == argument
        rules[0].premises[1].type == content
        rules[0].premises[1].inLambda
        rules[0].weight == Weights.TIE_BREAK
        rules[0].codegen.is(filled)
    }

    def 'a value is put into the presence type where the argument is absent, or its content is'() {
        Presence presence = Mock()
        Codegen value = Mock()
        Codegen wrap = Mock()
        Codegen wrapped = Mock()
        Codegen withDefault = Mock()
        Codegen result = Mock()
        Codegen present = null
        CodeContext context = Mock()

        when:
        def code = crossing.filled(presence, value)

        then:
        1 * presence.wrap() >> wrap
        1 * wrap.after(value) >> wrapped
        1 * presence.withDefault(value) >> Optional.of(withDefault)
        1 * withDefault.after { it instanceof Codegen } >> { Codegen first ->
            present = first
            result
        }
        0 * _

        when:
        def rendered = present.render(context)

        then:
        1 * context.value(Goal.ARGUMENT) >> CodeBlock.of('a')
        1 * wrapped.render(context) >> CodeBlock.of('wrap(7)')
        0 * _

        expect:
        code.is(result)
        rendered.toString() == 'java.util.Objects.requireNonNullElseGet(a, () -> wrap(7))'
    }

    def 'a default of a presence target goes to its content'() {
        Presence presence = Mock()
        TypeMirror type = Mock()
        def target = TypeUse.nonNull(type)
        def view = new ContainerView(presence, target)
        NullnessCrossing strategy = Spy()
        Answer answer = Mock()

        when:
        def answers = strategy.rules(Goals.crossing(type, 'x'), ctx).toList()

        then:
        _ * type.kind
        1 * ctx.containerOf(target) >> Optional.of(view)
        1 * strategy.contentDefaults(target, view, 'x', { it.key == 'defaultValue' }, ctx) >> Stream.of(answer)
        1 * strategy._
        0 * _

        expect:
        answers == [answer]
    }

    def 'a default of a sequence target is no default of its content'() {
        Sequence sequence = Mock()
        TypeMirror type = Mock()
        def target = TypeUse.nonNull(type)
        def view = new ContainerView(sequence, target)
        NullnessCrossing strategy = Spy()
        Answer answer = Mock()

        when:
        def answers = strategy.rules(Goals.crossing(type, 'x'), ctx).toList()

        then:
        _ * type.kind
        1 * ctx.containerOf(target) >> Optional.of(view)
        1 * strategy.defaults(target, 'x', { it.key == 'defaultValue' }, ctx) >> Stream.of(answer)
        1 * strategy._
        0 * _

        expect:
        answers == [answer]
    }

    def 'the content of a presence target takes the literal of its form: #literal'() {
        Presence presence = Mock()
        TypeMirror content = Mock()
        TextForm form = Mock()
        def target = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nullable(content))
        def view = new ContainerView(presence, target)
        NullnessCrossing strategy = Spy()
        Answer answer = Mock()

        when:
        def answers = strategy.contentDefaults(target, view, '7', defaultInput(), ctx).toList()

        then:
        1 * presence.withDefault { it instanceof Codegen } >> Optional.of(Mock(Codegen))
        _ * content.kind
        1 * ctx.textForm(TypeUse.nonNull(content)) >> Optional.of(form)
        1 * form.literal('7', TypeUse.nonNull(content), ctx) >> literal
        literals * strategy.literalContent(
                presence, { it.name == Goal.ARGUMENT && it.type.nullable }, CodeBlock.of('7'),
                defaultInput()) >>
                Stream.of(answer)
        1 * strategy.cannotCoerce(defaultInput(), '7', TypeUse.nonNull(content), ctx) >> Refusal.of(Subjects.none(), 'no')
        1 * strategy._
        0 * _

        expect:
        answers.size() == 1
        (answers[0] instanceof Refusal) == (literals == 0)

        where:
        literal                        | literals
        Optional.of(CodeBlock.of('7')) | 1
        Optional.empty()               | 0
    }

    def 'the content of a presence target without literals is made from the text: reference #reference'() {
        Presence presence = Mock()
        TypeMirror content = Mock()
        def target = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nullable(content))
        def view = new ContainerView(presence, target)
        NullnessCrossing strategy = Spy()
        Answer answer = Mock()

        when:
        def answers = strategy.contentDefaults(target, view, 'd', defaultInput(), ctx).toList()

        then:
        1 * presence.withDefault { it instanceof Codegen } >> Optional.of(Mock(Codegen))
        _ * content.kind
        1 * strategy.cannotCoerce(defaultInput(), 'd', TypeUse.nonNull(content), ctx) >> Refusal.of(Subjects.none(), 'no')
        1 * ctx.textForm(TypeUse.nonNull(content)) >> Optional.empty()
        1 * ctx.isReferenceType(TypeUse.nonNull(content)) >> reference
        texts * strategy.textContent(
                presence, { it.name == Goal.ARGUMENT }, TypeUse.nonNull(content), 'd', defaultInput(), ctx) >>
                Stream.of(answer)
        1 * strategy._
        0 * _

        expect:
        answers.size() == texts + 1
        answers.last() instanceof Refusal
        answers.last().fallback == reference

        where:
        reference | texts
        true      | 1
        false     | 0
    }

    private static DirectiveInput defaultInput() {
        DirectiveInput.scalar('defaultValue', 'fallback', Subjects.none())
    }

    private static CodeContext byNameInput(final Map<String, CodeBlock> values) {
        [value: { String name -> values[name] }] as CodeContext
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
