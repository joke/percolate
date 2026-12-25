package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link NullnessCrossing} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the refusal and the coalesce over-emission are driven entirely by stubbed seam
 * questions over opaque {@link TypeMirror} tokens; {@link io.github.joke.percolate.spi.LiteralCoercion} (a
 * production {@code spi} class, unchanged) still reads the target's raw {@code getKind()}/{@code asElement()}, which
 * are stubbed directly since they are not {@code ResolveCtx} seam questions. No javac.
 */
@Tag('unit')
class NullnessCrossingSpec extends Specification {

    ResolveCtx ctx = Mock()
    NullnessCrossing crossing = new NullnessCrossing()

    def 'a source that can be absent refuses a target without a default'() {
        DeclaredType stringType = Mock()
        TypeMirror sourceType = Mock()
        Place place = Mock()

        when:
        def offers = crossing.rules(
                Goals.demanding(TypeUse.nonNull(stringType), TypeUse.nullable(sourceType)), ctx).toList()
        def refusal = offers[0]
        def text = refusal.text.apply(place)

        then:
        1 * ctx.isOptional(stringType) >> false
        1 * ctx.isStream(stringType) >> false
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        1 * place.element >> false
        0 * _

        expect:
        offers.size() == 1
        refusal instanceof Refusal
        refusal.subject.is(Subjects.none())
        text == Optional.of(crossing.message("the target 'slot'", true, false))
    }

    def 'a #targetNullness target has a contradiction with a source that can be absent: #present'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        def demand = Goals.demanding(new TypeUse(type, targetNullness, []), TypeUse.nullable(sourceType))

        when:
        def refusal = crossing.contradiction(demand, ctx)

        then:
        (0..1) * ctx.isOptional(type) >> false
        (0..1) * ctx.isStream(type) >> false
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

        when:
        def refusal = crossing.contradiction(
                Goals.demanding(TypeUse.nonNull(type), TypeUse.nonNull(sourceType)), ctx)
        def text = refusal.get().text.apply(place)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * ctx.isOptional(sourceType) >> true
        1 * place.declared >> true
        1 * place.description() >> "the target 'slot'"
        1 * place.element >> false
        0 * _

        expect:
        text == Optional.of(crossing.message("the target 'slot'", false, false))
    }

    def 'a source that is always present is no contradiction'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def refusal = crossing.contradiction(
                Goals.demanding(TypeUse.nonNull(type), TypeUse.nonNull(sourceType)), ctx)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * ctx.isOptional(sourceType) >> false
        0 * _

        expect:
        refusal.empty
    }

    def 'an #kind target accepts each source, because it can be empty'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def refusal = crossing.contradiction(
                Goals.demanding(TypeUse.nonNull(type), TypeUse.nullable(sourceType)), ctx)

        then:
        1 * ctx.isOptional(type) >> optional
        (0..1) * ctx.isStream(type) >> !optional
        0 * _

        expect:
        refusal.empty

        where:
        kind       | optional
        'Optional' | true
        'Stream'   | false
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
        def text = refusal.get().text.apply(place)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * place.declared >> false
        0 * _

        expect:
        text.empty
    }

    def 'an element gets no defaultValue as a solution'() {
        TypeMirror type = Mock()
        Place place = Mock()

        when:
        def refusal = crossing.contradiction(Goals.element(TypeUse.nonNull(type), TypeUse.nullable(type)), ctx)
        def text = refusal.get().text.apply(place)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * place.declared >> true
        1 * place.description() >> 'an element'
        1 * place.element >> true
        0 * _

        expect:
        text == Optional.of(crossing.message('an element', true, true))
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
        def text = crossing.differentParts(source, target, ctx).get().apply(place)

        then:
        1 * ctx.isAssignable(source.type, target.type) >> true
        1 * ctx.fits(source, target) >> false
        1 * place.description() >> "the target 'slot'"
        _ * source.type.kind
        _ * target.type.kind
        _ * source.arguments[0].type.kind
        _ * target.arguments[0].type.kind
        0 * _

        expect:
        text == "the source of the target 'slot' has the type ${source.text()}, but the target has the type" +
                " ${target.text()}. Declare the same nullness, or add a method that converts it"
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

    def 'the message for a source that can be #absent names the target and the solutions'() {
        when:
        def message = crossing.message("the target 'name' in map(X)", isNullable, isElement)

        then:
        0 * _

        expect:
        message == "the source of the target 'name' in map(X) can be ${absent}, but the target is not @Nullable. Make" +
                " the target @Nullable, ${byDefault}or add a method ${method}"

        where:
        isNullable | isElement | absent  | byDefault                         | method
        true       | false     | 'null'  | 'declare a defaultValue in @Map, ' | 'that accepts null'
        false      | false     | 'empty' | 'declare a defaultValue in @Map, ' | 'with an Optional parameter'
        true       | true      | 'null'  | ''                                | 'that accepts null'
    }

    def 'a default over-emits a total scalar coalesce and the Optional coalesce'() {
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def specs = crossing.rules(Goals.crossing(stringType, 'unknown'), ctx).toList()
        def scalar = specs.find { !it.partial && it.premises[0].type.type.is(stringType) }
        def optional = specs.find { !it.partial && it.premises[0].type.type.is(optionalOfString) }
        def scalarRendered = scalar.codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()
        def optionalRendered = CodeBlock.of('$L\n', optional.codegen.render(singleInput(CodeBlock.of('$N', 'box')))).toString()

        then:
        1 * ctx.isDeclared(stringType) >> true
        2 * stringType.kind >> TypeKind.DECLARED
        1 * stringType.asElement() >> stringElement
        1 * stringElement.qualifiedName >> nameOf('java.lang.String')
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect: 'a total coalesce over a NULLABLE scalar port'
        scalar != null
        scalar.weight == Weights.NOOP
        scalar.premises[0].type.nullness == Nullability.NULLABLE

        and: 'a total coalesce over a present Optional<String> port'
        optional != null
        optional.premises[0].type.nullness == Nullability.NON_NULL

        and: 'each coalesce reads the argument, which owns the declared source, and consumes the declared default'
        specs*.label == ['coalesce', 'coalesce']
        specs*.premises*.first()*.name == [Goal.ARGUMENT, Goal.ARGUMENT]
        specs*.premises*.first()*.kind == [Premise.Kind.MEMBER, Premise.Kind.MEMBER]
        scalar.consumed == [DirectiveInput.scalar('defaultValue', 'unknown', Subjects.none())] as Set
        optional.consumed == scalar.consumed

        and: 'both coalesces render the coerced literal itself as the fallback operand'
        scalarRendered == 'java.util.Objects.requireNonNullElse(src, "unknown")'
        optionalRendered == 'box.orElse("unknown")\n'
    }

    def 'a nullable demand with a declared default coalesces too'() {
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def specs = crossing.rules(
                Goals.crossing(stringType, 'unknown', Nullability.NULLABLE), ctx).toList()

        then:
        2 * stringType.kind >> TypeKind.DECLARED
        1 * stringType.asElement() >> stringElement
        1 * stringElement.qualifiedName >> nameOf('java.lang.String')
        1 * ctx.isDeclared(stringType) >> true
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect:
        specs*.label == ['coalesce', 'coalesce']
        specs.every { !it.partial }
        specs[1].premises[0].type.argument(0).nullness == Nullability.NON_NULL
    }

    def 'coerces the default literal to a wrapper target type'() {
        DeclaredType integerType = Mock()
        TypeElement integerElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfInteger = Mock()

        when:
        def specs = crossing.rules(Goals.crossing(integerType, '0'), ctx).toList()
        def scalar = specs.find { !it.partial && it.premises[0].type.type.is(integerType) }

        then:
        2 * integerType.kind >> TypeKind.DECLARED
        1 * integerType.asElement() >> integerElement
        1 * integerElement.qualifiedName >> nameOf('java.lang.Integer')
        1 * ctx.isDeclared(integerType) >> true
        1 * ctx.isReferenceType(integerType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, integerType) >> optionalOfInteger
        0 * _

        expect:
        scalar != null
        scalar.premises[0].type.nullness == Nullability.NULLABLE
    }

    def 'emits nothing for a primitive target (a primitive can never be absent)'() {
        TypeMirror intType = Mock()

        when:
        def specs = crossing.rules(Goals.crossing(intType, '0'), ctx).toList()

        then:
        1 * intType.kind >> TypeKind.INT
        1 * ctx.isDeclared(intType) >> false
        1 * ctx.isReferenceType(intType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'an uncoercible default refuses the whole demand'() {
        DeclaredType integerType = Mock()
        TypeElement integerElement = Mock()

        when:
        def offers = crossing.rules(Goals.crossing(integerType, 'abc'), ctx).toList()
        def refusal = offers[0]

        then:
        2 * integerType.kind >> TypeKind.DECLARED
        1 * integerType.asElement() >> integerElement
        1 * integerElement.qualifiedName >> nameOf('java.lang.Integer')
        1 * ctx.simpleName(integerType) >> 'Integer'
        0 * _

        expect: 'a single refusal is emitted'
        offers.size() == 1
        refusal instanceof Refusal
        refusal.subject.is(Subjects.none())
        refusal.text.apply(null) == Optional.of("cannot coerce 'abc' to Integer")
    }

    def 'coalesce over-emits both the scalar and the Optional form'() {
        DeclaredType stringType = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def specs = crossing.coalesce(TypeUse.nonNull(stringType), CodeBlock.of('$S', 'fallback'), defaultInput(), ctx).toList()
        def scalarRendered = specs[0].codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()
        def optionalRendered = CodeBlock.of('$L\n', specs[1].codegen.render(singleInput(CodeBlock.of('$N', 'box')))).toString()

        then:
        1 * ctx.isDeclared(stringType) >> true
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect:
        specs.size() == 2
        specs*.label == ['coalesce', 'coalesce']
        specs[0].premises[0].type.type.is(stringType)
        specs[1].premises[0].type.type.is(optionalOfString)

        and: 'the scalar form coalesces through Objects, the Optional form through orElse'
        scalarRendered == 'java.util.Objects.requireNonNullElse(src, "fallback")'
        optionalRendered == 'box.orElse("fallback")\n'
    }

    def 'coalesce emits nothing for a target that is neither declared nor a reference'() {
        TypeMirror intType = Mock()

        when:
        def specs = crossing.coalesce(TypeUse.nonNull(intType), CodeBlock.of('$L', 0), defaultInput(), ctx).toList()

        then:
        1 * ctx.isDeclared(intType) >> false
        1 * ctx.isReferenceType(intType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'coalesceRule builds a rule at no cost that reads the argument and uses the default'() {
        def use = TypeUse.nullable(Mock(TypeMirror))
        OperationCodegen codegen = { inputs -> CodeBlock.of('x') }

        when:
        def rule = crossing.coalesceRule(use, codegen, defaultInput())

        then:
        0 * _

        expect:
        !rule.partial
        rule.label == 'coalesce'
        rule.weight == Weights.NOOP
        rule.premises == [Premise.member(Goal.ARGUMENT, use)]
        rule.consumed == [defaultInput()] as Set
    }

    def 'optionalOf is empty for a non-reference element'() {
        TypeMirror primitiveType = Mock()

        when:
        def optional = crossing.optionalOf(TypeUse.nonNull(primitiveType), ctx)

        then:
        1 * ctx.isReferenceType(primitiveType) >> false
        0 * _

        expect:
        optional.empty
    }

    def 'optionalOf is empty when Optional itself is not resolvable'() {
        DeclaredType stringType = Mock()

        when:
        def optional = crossing.optionalOf(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> null
        0 * _

        expect:
        optional.empty
    }

    def 'optionalOf wraps a reference element in Optional when resolvable'() {
        DeclaredType stringType = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def optional = crossing.optionalOf(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect:
        optional.get().type.is(optionalOfString)
        optional.get().argument(0).type.is(stringType)
    }

    private static DirectiveInput defaultInput() {
        DirectiveInput.scalar('defaultValue', 'fallback', Subjects.none())
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
