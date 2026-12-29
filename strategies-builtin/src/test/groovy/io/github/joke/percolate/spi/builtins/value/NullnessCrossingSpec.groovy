package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.CodeContext
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Answer
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.TextForm
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream
import javax.lang.model.element.TypeElement
import javax.lang.model.type.PrimitiveType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link NullnessCrossing} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the refusal and the coalesce over-emission are driven entirely by stubbed seam
 * questions over opaque {@link TypeMirror} tokens; the literals come from a
 * mocked {@link io.github.joke.percolate.spi.TextForm}. No javac.
 */
@Tag('unit')
class NullnessCrossingSpec extends Specification {

    ResolveCtx ctx = Mock()
    NullnessCrossing crossing = new NullnessCrossing()

    def 'a source that can be absent refuses a target without a default'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        Place place = Mock()

        when:
        def offers = crossing.rules(
                Goals.demanding(TypeUse.nonNull(type), TypeUse.nullable(sourceType)), ctx).toList()
        def text = offers[0].reason.apply(place)
        def correction = offers[0].correction.apply(place)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        _ * type.kind
        _ * sourceType.kind
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        1 * place.element >> false
        0 * _

        expect:
        offers.size() == 1
        offers[0] instanceof Refusal
        offers[0].subject.is(Subjects.none())
        text.get().startsWith("the source of the target 'slot' can be null, but the target is not @Nullable")
        correction.get().endsWith("method such as '${TypeUse.nonNull(type).text()} convert(${TypeUse.nullable(sourceType).text()} source)'")
    }

    def 'a #targetNullness target has a contradiction with a nullable source: #present'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        def demand = Goals.demanding(new TypeUse(type, targetNullness, []), TypeUse.nullable(sourceType))

        when:
        def refusal = crossing.contradiction(demand, ctx)

        then:
        (present ? 1 : 0) * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        _ * type.kind
        _ * sourceType.kind
        0 * _

        expect:
        refusal.present == present

        where:
        targetNullness       | present
        Nullability.NON_NULL | true
        Nullability.NULLABLE | false
    }

    def 'an Optional source that can be empty gets a message for an Optional'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        Place place = Mock()
        def source = TypeUse.nonNull(sourceType, TypeUse.nonNull(type))

        when:
        def refusal = crossing.contradiction(Goals.demanding(TypeUse.nonNull(type), source), ctx)
        def text = refusal.get().reason.apply(place)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.containerOf(source) >> Optional.of(new ContainerView(Mock(Presence), source))
        _ * type.kind
        _ * sourceType.kind
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        0 * _

        expect:
        text.get().startsWith("the source of the target 'slot' can be empty")
    }

    def 'a source that is always present is no contradiction'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def refusal = crossing.contradiction(
                Goals.demanding(TypeUse.nonNull(type), TypeUse.nonNull(sourceType)), ctx)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.containerOf(TypeUse.nonNull(sourceType)) >> Optional.empty()
        0 * _

        expect:
        refusal.empty
    }

    def 'a presence type accepts each source, because it can be empty'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        def target = TypeUse.nonNull(type, TypeUse.nonNull(sourceType))

        when:
        def refusal = crossing.contradiction(Goals.demanding(target, TypeUse.nullable(sourceType)), ctx)

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(Mock(Presence), target))
        0 * _

        expect:
        refusal.empty
    }

    def 'a sequence does not stand for an absent value'() {
        TypeMirror type = Mock()
        def target = TypeUse.nonNull(type, TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def accepts = crossing.acceptsAbsence(target, ctx)

        then:
        1 * ctx.containerOf(target) >> Optional.of(new ContainerView(Mock(Sequence), target))
        0 * _

        expect:
        !accepts
    }

    def 'a goal without a source has no contradiction'() {
        TypeMirror type = Mock()

        when:
        def refusal = crossing.contradiction(Goals.crossing(type), ctx)

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'an intermediate value gets no text, because the author did not declare it'() {
        TypeMirror type = Mock()
        Place place = Mock()

        when:
        def refusal = crossing.contradiction(Goals.demanding(TypeUse.nonNull(type), TypeUse.nullable(type)), ctx)
        def text = refusal.get().reason.apply(place)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        _ * type.kind
        1 * place.declared >> false
        0 * _

        expect:
        text.empty
    }

    def 'an element gets no defaultValue as a solution'() {
        TypeMirror type = Mock()
        Place place = Mock()

        when:
        def refusal = crossing.contradiction(Goals.demanding(TypeUse.nonNull(type), TypeUse.nullable(type)), ctx)
        def correction = refusal.get().correction.apply(place)

        then:
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        _ * type.kind
        1 * place.element >> true
        0 * _

        expect:
        !correction.get().contains('defaultValue')
    }

    def 'a source that differs only in a type argument is a contradiction that names both types: #present'() {
        TypeMirror string = Mock()
        TypeMirror list = Mock()
        TypeMirror otherList = Mock()
        def source = TypeUse.nonNull(otherList, TypeUse.nullable(string))
        def target = TypeUse.nullable(list, TypeUse.nonNull(string))

        when:
        def text = crossing.differentParts(source, target, ctx)

        then:
        1 * ctx.isAssignable(otherList, list) >> assignable
        calls * ctx.fits(source.withNullness(Nullability.NULLABLE), target) >> fits
        0 * _

        expect:
        text.present == present

        where:
        assignable | fits  | calls | present
        true       | false | 1     | true
        true       | true  | 1     | false
        false      | false | 0     | false
    }

    def 'the text for different parts names the place and both types'() {
        def source = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nullable(Mock(TypeMirror)))
        def target = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nonNull(Mock(TypeMirror)))
        Place place = Mock()

        when:
        def refusal = crossing.differentParts(source, target, ctx).get()
        def text = refusal.reason.apply(place)
        def correction = refusal.correction.apply(place)

        then:
        1 * ctx.isAssignable(source.type, target.type) >> true
        1 * ctx.fits(source, target) >> false
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        _ * source.type.kind
        _ * target.type.kind
        _ * source.arguments[0].type.kind
        _ * target.arguments[0].type.kind
        0 * _

        expect:
        text.get() ==
                "the source of the target 'slot' has the type ${source.text()}, but the target has the type ${target.text()}"
                        .toString()
        correction == Optional.of('Declare the same nullness, or add a method that converts it')
    }

    def 'a goal whose source differs only in a type argument is refused'() {
        def source = TypeUse.nonNull(Mock(TypeMirror, name: 'list'), TypeUse.nullable(Mock(TypeMirror, name: 'item')))
        def target = TypeUse.nullable(Mock(TypeMirror, name: 'other'), TypeUse.nonNull(Mock(TypeMirror, name: 'item')))

        when:
        def refusal = crossing.contradiction(Goals.demanding(target, source), ctx)

        then:
        1 * ctx.isAssignable(source.type, target.type) >> true
        1 * ctx.fits(source.withNullness(Nullability.NULLABLE), target) >> false
        0 * _

        expect:
        refusal.present
    }

    def 'a type without arguments has no parts to compare'() {
        def raw = TypeUse.nonNull(Mock(TypeMirror))
        def described = TypeUse.nonNull(Mock(TypeMirror), raw)

        when:
        def answers = [[raw, raw], [raw, described], [described, raw], [described, described]]
                .collect { source, demanded -> new NullnessCrossing().hasNoParts(source, demanded) }

        then:
        0 * _

        expect:
        answers == [true, true, true, false]
    }

    def 'the message for a source that can be #absent names the target'() {
        when:
        def message = crossing.message("the target 'name' in map(X)", isNullable)

        then:
        0 * _

        expect:
        message == "the source of the target 'name' in map(X) can be ${absent}, but the target is not @Nullable"

        where:
        isNullable | absent
        true       | 'null'
        false      | 'empty'
    }

    def 'only the value of a binding can have a default: element #isElement'() {
        expect:
        new NullnessCrossing().defaultSolution(isElement) == expected

        where:
        isElement | expected
        false     | 'declare a defaultValue in @Map, '
        true      | ''
    }

    def 'the solution for #what names the ways to solve it'() {
        NullnessCrossing crossing = Spy()

        when:
        def solution = crossing.solution(isElement, "'B f(A source)'")

        then:
        1 * crossing.defaultSolution(isElement) >> byDefault
        1 * crossing._
        0 * _

        expect:
        solution == "Make the target @Nullable, ${byDefault}or add a method such as 'B f(A source)'"

        where:
        what        | isElement | byDefault
        'a target'  | false     | 'declare a defaultValue in @Map, '
        'an element' | true     | ''
    }

    def 'a literal default is over the argument of the target, from a nullable value and from an Optional'() {
        TypeMirror type = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfType = Mock()

        when:
        def rules = crossing.literalDefaults(
                TypeUse.nonNull(type), CodeBlock.of('$S', 'x'), defaultInput(), ctx).toList()
        def nullable = rules[0].codegen.render(singleInput(CodeBlock.of('src'))).toString()
        def optional = CodeBlock.of('$L\n', rules[1].codegen.render(singleInput(CodeBlock.of('box')))).toString()

        then:
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, type) >> optionalOfType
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
        TypeElement stringElement = Mock()

        when:
        def rules = crossing.textDefaults(TypeUse.nonNull(type), 'x', defaultInput(), ctx).toList()
        def code = rules[0].codegen.render(byNameInput((Goal.ARGUMENT): CodeBlock.of('a'), fallback: CodeBlock.of('f')))

        then:
        1 * ctx.typeElementNamed('java.lang.String') >> stringElement
        1 * stringElement.asType() >> string
        1 * ctx.typeElementNamed('java.util.Optional') >> null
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
        1 * ctx.simpleName(type) >> 'Integer'
        1 * ctx.isPrimitive(type) >> false
        1 * ctx.textFormsOf(type) >> [form]
        1 * form.literal('abc', type, ctx) >> Optional.empty()
        0 * _

        expect:
        offers*.class == [Refusal]
        offers[0].subject.is(Subjects.none())
        offers[0].reason.apply(null) == Optional.of("cannot coerce 'abc' to Integer")
    }

    def 'two forms of the target are refused, and the text is not converted'() {
        TypeMirror type = Mock()
        TextForm first = Mock()
        TextForm second = Mock()

        when:
        def offers = crossing.defaults(TypeUse.nonNull(type), 'x', defaultInput(), ctx).toList()

        then:
        2 * ctx.simpleName(type) >> 'Locale'
        1 * ctx.isPrimitive(type) >> false
        1 * ctx.textFormsOf(type) >> [first, second]
        0 * _

        expect:
        offers*.class == [Refusal]
        offers[0].subject.is(Subjects.none())
        offers[0].reason.apply(null).get().startsWith('percolate finds more than one form')
    }

    def 'two forms of the content of a presence target are refused'() {
        Presence presence = Mock()
        TypeMirror content = Mock()
        TextForm first = Mock()
        TextForm second = Mock()
        def target = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nullable(content))

        when:
        def offers = crossing.contentDefaults(
                target, new ContainerView(presence, target), 'x', defaultInput(), ctx).toList()

        then:
        1 * presence.withDefault { it instanceof Codegen } >> Optional.of(Mock(Codegen))
        _ * content.kind
        1 * ctx.textFormsOf(content) >> [first, second]
        2 * ctx.simpleName(content) >> 'Locale'
        0 * _

        expect:
        offers*.class == [Refusal]
        offers[0].subject.is(Subjects.none())
        offers[0].reason.apply(null).get().startsWith('percolate finds more than one form for the text of Locale')
    }

    def 'a type that is neither primitive with a form nor a reference refuses the default'() {
        TypeMirror type = Mock()

        when:
        def offers = crossing.defaults(TypeUse.nonNull(type), 'x', defaultInput(), ctx).toList()

        then:
        _ * type.kind
        1 * ctx.simpleName(type) >> 'T'
        1 * ctx.isPrimitive(type) >> false
        1 * ctx.textFormsOf(type) >> []
        1 * ctx.isReferenceType(type) >> false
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
        1 * ctx.typeElementNamed('java.util.Optional') >> null
        0 * _

        expect:
        optional.empty
    }

    def 'optionalOf wraps an element in Optional'() {
        TypeMirror stringType = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def optional = crossing.optionalOf(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect:
        optional.get() == TypeUse.nonNull(optionalOfString, TypeUse.nonNull(stringType))
    }

    def 'a nullable target of a type without literals gets a value from the text or from an Optional'() {
        TypeMirror type = Mock()
        TypeMirror string = Mock()
        TypeMirror optionalOfType = Mock()
        TypeElement stringElement = Mock()
        TypeElement optionalElement = Mock()

        when:
        def offers = crossing.rules(Goals.crossing(type, 'x', Nullability.NULLABLE), ctx).toList()
        def code = offers[1].codegen.render(byNameInput((Goal.ARGUMENT): CodeBlock.of('a'), fallback: CodeBlock.of('f')))

        then:
        _ * type.kind >> TypeKind.NONE
        1 * ctx.containerOf(TypeUse.nonNull(type)) >> Optional.empty()
        1 * ctx.simpleName(type) >> 'T'
        1 * ctx.isPrimitive(type) >> false
        1 * ctx.textFormsOf(type) >> []
        1 * ctx.isReferenceType(type) >> true
        1 * ctx.typeElementNamed('java.lang.String') >> stringElement
        1 * stringElement.asType() >> string
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, type) >> optionalOfType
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
        _ * type.kind
        1 * ctx.simpleName(type) >> 'int'
        1 * ctx.isPrimitive(type) >> true
        1 * ctx.boxed(type) >> boxed
        1 * ctx.textFormsOf(type) >> [form]
        1 * form.literal('5', type, ctx) >> Optional.of(CodeBlock.of('5'))
        1 * ctx.typeElementNamed('java.util.Optional') >> null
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
        1 * ctx.simpleName(type) >> 'Latch'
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
        TypeElement stringElement = Mock()
        def content = TypeUse.nonNull(Mock(TypeMirror))
        def argument = Premise.member(Goal.ARGUMENT, TypeUse.nullable(Mock(TypeMirror)))
        NullnessCrossing strategy = Spy()

        when:
        def rules = strategy.textContent(presence, argument, content, 'x', defaultInput(), ctx).toList()

        then:
        1 * ctx.typeElementNamed('java.lang.String') >> stringElement
        1 * stringElement.asType() >> string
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
        1 * ctx.textFormsOf(content) >> [form]
        1 * form.literal('7', content, ctx) >> literal
        literals * strategy.literalContent(
                presence, { it.name == Goal.ARGUMENT && it.type.nullable }, CodeBlock.of('7'),
                defaultInput()) >>
                Stream.of(answer)
        1 * strategy.cannotCoerce(defaultInput(), '7', content, ctx) >> Refusal.of(Subjects.none(), 'no')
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
        1 * strategy.cannotCoerce(defaultInput(), 'd', content, ctx) >> Refusal.of(Subjects.none(), 'no')
        1 * ctx.textFormsOf(content) >> []
        1 * ctx.isReferenceType(content) >> reference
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
