package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.DeclaredSource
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
                Demands.withSource(stringType, Nullability.NON_NULL, sourceType, Nullability.NULLABLE), ctx).toList()
        def refusal = offers[0]

        then:
        1 * ctx.isOptional(stringType) >> false
        1 * ctx.isStream(stringType) >> false
        0 * _

        expect:
        offers.size() == 1
        refusal instanceof Offer.Refusal
        refusal.subject.is(Subjects.none())
        refusal.message == crossing.message("the target 'slot'", true)
    }

    def 'a #targetNullness target has a contradiction with a source that can be absent: #present'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        def demand = Demands.withSource(type, targetNullness, sourceType, Nullability.NULLABLE)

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
        Nullability.UNKNOWN  | true
        Nullability.NULLABLE | false
    }

    def 'an Optional source that can be empty gets a message for an Optional'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def refusal = crossing.contradiction(
                Demands.withSource(type, Nullability.NON_NULL, sourceType, Nullability.NON_NULL), ctx)

        then:
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * ctx.isOptional(sourceType) >> true
        0 * _

        expect:
        refusal.get().message == crossing.message("the target 'slot'", false)
    }

    def 'a source that is always present is no contradiction'() {
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def refusal = crossing.contradiction(
                Demands.withSource(type, Nullability.NON_NULL, sourceType, Nullability.NON_NULL), ctx)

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
                Demands.withSource(type, Nullability.NON_NULL, sourceType, Nullability.NULLABLE), ctx)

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
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        0 * _

        expect:
        refusal.empty
    }

    def 'an intermediate value has no contradiction, because the author did not declare it'() {
        TypeMirror type = Mock()
        ProduceDemand demand = Mock()

        when:
        def refusal = crossing.contradiction(demand, ctx)

        then:
        1 * demand.targetType() >> type
        1 * demand.targetNullness() >> Nullability.NON_NULL
        1 * ctx.isOptional(type) >> false
        1 * ctx.isStream(type) >> false
        1 * demand.source() >> Optional.of(new DeclaredSource(type, Nullability.NULLABLE))
        1 * demand.declaredTarget() >> Optional.empty()
        0 * _

        expect:
        refusal.empty
    }

    def 'the message for a source that can be #absent names the target and three solutions'() {
        when:
        def message = crossing.message("the target 'name' in map(X)", isNullable)

        then:
        0 * _

        expect:
        message == "the source of the target 'name' in map(X) can be ${absent}, but the target is not @Nullable. Make" +
                " the target @Nullable, declare a defaultValue in @Map, or add a method ${method}"

        where:
        isNullable | absent  | method
        true       | 'null'  | 'that accepts null'
        false      | 'empty' | 'with an Optional parameter'
    }

    def 'a default over-emits a total scalar coalesce and the Optional coalesce'() {
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def specs = crossing.expand(Demands.crossing(stringType, 'name', 'unknown'), ctx)*.spec
        def scalar = specs.find { !it.partial && it.ports[0].type.is(stringType) }
        def optional = specs.find { !it.partial && it.ports[0].type.is(optionalOfString) }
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
        scalar.ports[0].nullness == Nullability.NULLABLE
        scalar.outputType.is(stringType)
        scalar.outputNullness == Nullability.NON_NULL

        and: 'a total coalesce over a present Optional<String> port'
        optional != null
        optional.ports[0].nullness == Nullability.NON_NULL
        optional.outputType.is(stringType)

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
        specs.every { !it.partial }
    }

    def 'coerces the default literal to a wrapper target type'() {
        DeclaredType integerType = Mock()
        TypeElement integerElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfInteger = Mock()

        when:
        def specs = crossing.expand(Demands.crossing(integerType, 'n', '0'), ctx)*.spec
        def scalar = specs.find { !it.partial && it.ports[0].type.is(integerType) }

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
        scalar.outputType.is(integerType)
        scalar.ports[0].nullness == Nullability.NULLABLE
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
        def specs = crossing.coalesce(stringType, CodeBlock.of('$S', 'fallback'), defaultInput(), ctx).toList()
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
        specs[0].ports[0].type.is(stringType)
        specs[1].ports[0].type.is(optionalOfString)

        and: 'the scalar form coalesces through Objects, the Optional form through orElse'
        scalarRendered == 'java.util.Objects.requireNonNullElse(src, "fallback")'
        optionalRendered == 'box.orElse("fallback")\n'
    }

    def 'coalesce emits nothing for a target that is neither declared nor a reference'() {
        TypeMirror intType = Mock()

        when:
        def specs = crossing.coalesce(intType, CodeBlock.of('$L', 0), defaultInput(), ctx).toList()

        then:
        1 * ctx.isDeclared(intType) >> false
        1 * ctx.isReferenceType(intType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'coalesceSpec builds a total NOOP spec over the given port'() {
        DeclaredType stringType = Mock()
        def port = Port.byTypeOrDecline('value', stringType, Nullability.NULLABLE)
        OperationCodegen codegen = { inputs -> CodeBlock.of('x') }

        when:
        def spec = crossing.coalesceSpec(port, stringType, codegen,
                DirectiveInput.scalar('defaultValue', 'fallback', Subjects.none()))

        then:
        0 * _

        expect:
        !spec.partial
        spec.label == 'coalesce'
        spec.weight == Weights.NOOP
        spec.ports == [port]
        spec.outputNullness == Nullability.NON_NULL
        spec.consumed == [DirectiveInput.scalar('defaultValue', 'fallback', Subjects.none())] as Set
    }

    def 'optionalOf is empty for a non-reference element'() {
        TypeMirror primitiveType = Mock()

        when:
        def optional = crossing.optionalOf(primitiveType, ctx)

        then:
        1 * ctx.isReferenceType(primitiveType) >> false
        0 * _

        expect:
        optional.empty
    }

    def 'optionalOf is empty when Optional itself is not resolvable'() {
        DeclaredType stringType = Mock()

        when:
        def optional = crossing.optionalOf(stringType, ctx)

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
        def optional = crossing.optionalOf(stringType, ctx)

        then:
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect:
        optional.get().is(optionalOfString)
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
