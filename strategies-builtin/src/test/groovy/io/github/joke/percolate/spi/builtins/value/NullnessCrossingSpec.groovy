package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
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

        when:
        def offers = crossing.expand(
                Demands.demanding(TypeUse.nonNull(stringType), TypeUse.nullable(sourceType)), ctx).toList()
        def refusal = offers[0]

        then:
        1 * ctx.isOptional(stringType) >> false
        1 * ctx.isStream(stringType) >> false
        0 * _

        expect:
        offers.size() == 1
        refusal instanceof Offer.Refusal
        refusal.subject.is(Subjects.none())
        refusal.message == crossing.message("the target 'slot'", true, false)
    }

    def 'a #targetNullness target has a contradiction with a source that can be absent: #present'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        def demand = Demands.demanding(new TypeUse(type, targetNullness, []), TypeUse.nullable(sourceType))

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

        when:
        def refusal = crossing.contradiction(
                Demands.demanding(TypeUse.nonNull(type), TypeUse.nonNull(sourceType)), ctx)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * ctx.isOptional(sourceType) >> true
        0 * _

        expect:
        refusal.get().message == crossing.message("the target 'slot'", false, false)
    }

    def 'a source that is always present is no contradiction'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def refusal = crossing.contradiction(
                Demands.demanding(TypeUse.nonNull(type), TypeUse.nonNull(sourceType)), ctx)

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
                Demands.demanding(TypeUse.nonNull(type), TypeUse.nullable(sourceType)), ctx)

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

    def 'a demand without a declared source has no contradiction'() {
        TypeMirror type = Mock()

        when:
        def refusal = crossing.contradiction(Demands.crossing(type, "the target 'name'"), ctx)

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'an intermediate value has no contradiction, because the author did not declare it'() {
        ProduceDemand demand = Mock()

        when:
        def refusal = crossing.contradiction(demand, ctx)

        then:
        1 * demand.source() >> Optional.of(TypeUse.nullable(Mock(TypeMirror)))
        1 * demand.declaredTarget() >> Optional.empty()
        0 * _

        expect:
        refusal.empty
    }

    def 'an element gets no defaultValue as a solution'() {
        TypeMirror type = Mock()

        when:
        def refusal = crossing.contradiction(Demands.element(TypeUse.nonNull(type), TypeUse.nullable(type)), ctx)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        0 * _

        expect:
        refusal.get().message == crossing.message('an element', true, true)
    }

    def 'a source that differs only in a type argument is a contradiction that names both types: #present'() {
        TypeMirror string = Mock()
        TypeMirror list = Mock()
        TypeMirror otherList = Mock()
        def source = TypeUse.nonNull(otherList, TypeUse.nullable(string))
        def target = TypeUse.nullable(list, TypeUse.nonNull(string))

        when:
        def refusal = crossing.contradiction(Demands.demanding(target, source), ctx)

        then:
        1 * ctx.isAssignable(otherList, list) >> assignable
        calls * ctx.fits(source.withNullness(Nullability.NULLABLE), target) >> fits
        0 * _

        expect:
        refusal*.message == (present ? ["the source of the target 'slot' has the type ${source.text()}, but the target has" +
                " the type ${target.text()}. Declare the same nullness, or add a method that converts it"] : [])

        where:
        assignable | fits  | calls | present
        true       | false | 1     | true
        true       | true  | 1     | false
        false      | false | 0     | false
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
        def specs = crossing.expand(Demands.crossing(stringType, 'name', 'unknown'), ctx)*.spec
        def scalar = specs.find { !it.partial && it.ports[0].use.type.is(stringType) }
        def optional = specs.find { !it.partial && it.ports[0].use.type.is(optionalOfString) }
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
        scalar.childScope.empty
        scalar.ports[0].use.nullness == Nullability.NULLABLE
        scalar.output.type.is(stringType)
        scalar.output.nullness == Nullability.NON_NULL

        and: 'a total coalesce over a present Optional<String> port'
        optional != null
        optional.ports[0].use.nullness == Nullability.NON_NULL
        optional.output.type.is(stringType)

        and: 'each coalesce reads the argument, which owns the declared source, and consumes the declared default'
        specs*.label == ['coalesce', 'coalesce']
        specs*.ports*.first()*.name == [Port.ARGUMENT, Port.ARGUMENT]
        specs*.ports*.first()*.subTarget == [true, true]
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
        def specs = crossing.expand(
                Demands.crossing(stringType, 'name', 'unknown', Nullability.NULLABLE), ctx)*.spec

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
        specs.every { !it.partial && it.output.nullness == Nullability.NON_NULL }
    }

    def 'coerces the default literal to a wrapper target type'() {
        DeclaredType integerType = Mock()
        TypeElement integerElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfInteger = Mock()

        when:
        def specs = crossing.expand(Demands.crossing(integerType, 'n', '0'), ctx)*.spec
        def scalar = specs.find { !it.partial && it.ports[0].use.type.is(integerType) }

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
        scalar.output.type.is(integerType)
        scalar.ports[0].use.nullness == Nullability.NULLABLE
    }

    def 'emits nothing for a primitive target (a primitive can never be absent)'() {
        TypeMirror intType = Mock()

        when:
        def specs = crossing.expand(Demands.crossing(intType, 'n', '0'), ctx).toList()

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
        def offers = crossing.expand(Demands.crossing(integerType, 'n', 'abc'), ctx).toList()
        def refusal = offers[0]

        then:
        2 * integerType.kind >> TypeKind.DECLARED
        1 * integerType.asElement() >> integerElement
        1 * integerElement.qualifiedName >> nameOf('java.lang.Integer')
        1 * ctx.simpleName(integerType) >> 'Integer'
        0 * _

        expect: 'a single refusal is emitted'
        offers.size() == 1
        refusal instanceof Offer.Refusal
        refusal.subject.is(Subjects.none())
        refusal.message == "cannot coerce 'abc' to Integer"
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
        specs[0].ports[0].use.type.is(stringType)
        specs[1].ports[0].use.type.is(optionalOfString)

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

    def 'coalesceSpec builds a total NOOP spec over the given port'() {
        DeclaredType stringType = Mock()
        def port = Port.byTypeOrDecline('value', TypeUse.nullable(stringType))
        OperationCodegen codegen = { inputs -> CodeBlock.of('x') }

        when:
        def spec = crossing.coalesceSpec(port, TypeUse.nonNull(stringType), codegen,
                DirectiveInput.scalar('defaultValue', 'fallback', Subjects.none()))

        then:
        0 * _

        expect:
        !spec.partial
        spec.label == 'coalesce'
        spec.weight == Weights.NOOP
        spec.ports == [port]
        spec.output.nullness == Nullability.NON_NULL
        spec.consumed == [DirectiveInput.scalar('defaultValue', 'fallback', Subjects.none())] as Set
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
