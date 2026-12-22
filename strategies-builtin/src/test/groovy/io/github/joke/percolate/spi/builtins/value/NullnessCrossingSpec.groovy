package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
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
 * {@code cutover-strategies-to-mock-seam}): the guard/coalesce over-emission is driven entirely by stubbed seam
 * questions over opaque {@link TypeMirror} tokens; {@link io.github.joke.percolate.spi.LiteralCoercion} (a
 * production {@code spi} class, unchanged) still reads the target's raw {@code getKind()}/{@code asElement()}, which
 * are stubbed directly since they are not {@code ResolveCtx} seam questions. No javac.
 */
@Tag('unit')
class NullnessCrossingSpec extends Specification {

    ResolveCtx ctx = Mock()
    NullnessCrossing crossing = new NullnessCrossing()

    // Below every other strategy's default, so a crossing is applied before anything else competes for the slot.
    def 'priority outcompetes the default strategy priority'() {
        when:
        def priority = crossing.priority()

        then:
        0 * _

        expect:
        priority == -1
    }

    def 'emits a partial requireNonNull for a non-null reference-scalar demand'() {
        DeclaredType stringType = Mock()

        when:
        def specs = crossing.expand(Demands.crossing(stringType, 'name'), ctx)*.spec
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()

        then:
        2 * ctx.isDeclared(stringType) >> true
        0 * _

        expect:
        specs*.label == ['requireNonNull', 'requireNonNull']
        def spec = specs[0]
        spec.partial
        spec.weight == Weights.NOOP
        spec.childScope.empty
        spec.codegen instanceof OperationCodegen
        spec.ports[0].type.is(stringType)
        spec.ports[0].nullness == Nullability.NULLABLE
        spec.ports[0].selector == Port.Selector.BY_TYPE && spec.ports[0].onMiss == Port.OnMiss.DECLINE
        spec.outputType.is(stringType)
        spec.outputNullness == Nullability.NON_NULL

        and: 'the guard is offered again, last, over a value that another operation can produce'
        specs[1].ports[0].onMiss == Port.OnMiss.MINT

        and: 'the rendered guard names the slot in its message (design D7 repatriation of NullnessCrossingEndToEndSpec)'
        rendered.contains('requireNonNull')
        rendered.contains("source for slot 'name' is null but target is non-null")
    }

    def 'a nullable demand needs no crossing'() {
        DeclaredType stringType = Mock()

        when:
        def specs = crossing.expand(Demands.forTarget(stringType, Nullability.NULLABLE), ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def 'a default over-emits a total scalar coalesce and the Optional coalesce alongside the partial requireNonNull'() {
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()
        TypeElement optionalElement = Mock()
        TypeMirror optionalOfString = Mock()

        when:
        def specs = crossing.expand(Demands.crossing(stringType, 'name', 'unknown'), ctx)*.spec
        def scalar = specs.find { !it.partial && it.ports[0].type.is(stringType) }
        def optional = specs.find { !it.partial && it.ports[0].type.is(optionalOfString) }
        def guardRendered = specs.find { it.partial }.codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()
        def scalarRendered = scalar.codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()
        def optionalRendered = CodeBlock.of('$L\n', optional.codegen.render(singleInput(CodeBlock.of('$N', 'box')))).toString()

        then:
        4 * ctx.isDeclared(stringType) >> true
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

        and: 'the partial requireNonNull is also offered (totality picks coalesce in extraction)'
        specs.any { it.partial }

        and: 'the forms over an in-scope source come first, then the guard and the coalesce over a produced value'
        specs*.label == ['requireNonNull', 'coalesce', 'coalesce', 'requireNonNull', 'coalesce']
        specs.every { it.ports[0].selector == Port.Selector.BY_TYPE }
        specs*.ports*.first()*.onMiss ==
                [Port.OnMiss.DECLINE, Port.OnMiss.DECLINE, Port.OnMiss.DECLINE, Port.OnMiss.MINT, Port.OnMiss.MINT]

        and: 'a produced form renders the same code as its in-scope form'
        rendered(specs[3]) == rendered(specs[0])
        rendered(specs[4]) == rendered(specs[1])

        and: 'the guard names the demand\'s binding slot, and both coalesces consume the declared default'
        guardRendered == 'java.util.Objects.requireNonNull(src, "source for slot \'name\' is null but target is non-null")'
        scalar.consumed == [DirectiveInput.scalar('defaultValue', 'unknown', Subjects.none())] as Set
        optional.consumed == scalar.consumed

        and: 'both coalesces render the coerced literal itself as the fallback operand'
        scalarRendered == 'java.util.Objects.requireNonNullElse(src, "unknown")'
        optionalRendered == 'box.orElse("unknown")\n'
    }

    // A nullable target still uses its declared fallback; only the requireNonNull guard is tied to NON_NULL.
    def 'a nullable demand with a declared default coalesces without any guard'() {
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
        4 * ctx.isDeclared(integerType) >> true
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
        4 * ctx.isDeclared(intType) >> false
        1 * ctx.isReferenceType(intType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'an uncoercible default refuses the whole demand, dropping the partial guard'() {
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

        expect: 'a single refusal is emitted — no partial requireNonNull guard survives (design D1)'
        offers.size() == 1
        refusal instanceof Offer.Refusal
        refusal.subject.is(Subjects.none())
        refusal.message == "cannot coerce 'abc' to Integer"
    }

    def 'guardOnly stays silent when the target is not NON_NULL'() {
        DeclaredType stringType = Mock()

        when:
        def offers = crossing.guardOnly(stringType, 'name', false, ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    def 'guardOnly offers the requireNonNull guard over both inputs when the target is NON_NULL'() {
        DeclaredType stringType = Mock()

        when:
        def offers = crossing.guardOnly(stringType, 'name', true, ctx).toList()

        then:
        2 * ctx.isDeclared(stringType) >> true
        0 * _

        expect:
        offers.size() == 2
        offers.every { it.spec.partial }
        offers*.spec*.label == ['requireNonNull', 'requireNonNull']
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

    def 'requireNonNullGuard is empty when the target is not NON_NULL-guarded'() {
        DeclaredType stringType = Mock()

        when:
        def specs = crossing.requireNonNullGuard(stringType, 'name', false, ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def 'requireNonNullGuard is empty when the target is not declared even if guarded'() {
        TypeMirror primitiveType = Mock()

        when:
        def specs = crossing.requireNonNullGuard(primitiveType, 'name', true, ctx).toList()

        then:
        1 * ctx.isDeclared(primitiveType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'requireNonNullGuard emits one requireNonNull spec when guarded and declared'() {
        DeclaredType stringType = Mock()

        when:
        def specs = crossing.requireNonNullGuard(stringType, 'name', true, ctx).toList()

        then:
        1 * ctx.isDeclared(stringType) >> true
        0 * _

        expect:
        specs.size() == 1
    }

    def 'requireNonNull builds a partial NOOP spec whose message names the slot'() {
        DeclaredType stringType = Mock()
        def port = Port.byTypeOrDecline('value', stringType, Nullability.NULLABLE)

        when:
        def spec = crossing.requireNonNull(port, stringType, 'name')
        def rendered = spec.codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()

        then:
        0 * _

        expect:
        spec.partial
        spec.ports == [port]
        spec.weight == Weights.NOOP
        spec.outputType.is(stringType)
        spec.outputNullness == Nullability.NON_NULL
        rendered == 'java.util.Objects.requireNonNull(src, "source for slot \'name\' is null but target is non-null")'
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

    def 'producedGuard is offered only for a non-null declared target (#guarded, #declared)'() {
        TypeMirror target = Mock()

        when:
        def specs = crossing.producedGuard(target, 'name', guarded, ctx).toList()

        then:
        reads * ctx.isDeclared(target) >> declared
        0 * _

        expect:
        specs*.label == labels

        where:
        guarded | declared | reads | labels
        true    | true     | 1     | ['requireNonNull']
        true    | false    | 1     | []
        false   | true     | 0     | []
    }

    def 'producedCoalesce is offered only for a non-null declared target (#guarded, #declared)'() {
        TypeMirror target = Mock()

        when:
        def specs = crossing.producedCoalesce(target, CodeBlock.of('$S', 'fallback'), guarded, defaultInput(), ctx).toList()

        then:
        reads * ctx.isDeclared(target) >> declared
        0 * _

        expect:
        specs*.label == labels

        where:
        guarded | declared | reads | labels
        true    | true     | 1     | ['coalesce']
        true    | false    | 1     | []
        false   | true     | 0     | []
    }

    def 'a produced form demands the nullable value under a port name of its own'() {
        TypeMirror target = Mock()

        when:
        def guard = crossing.producedGuard(target, 'name', true, ctx).toList()[0]
        def coalesce = crossing.producedCoalesce(target, CodeBlock.of('$S', 'fallback'), true, defaultInput(), ctx).toList()[0]

        then:
        2 * ctx.isDeclared(target) >> true
        0 * _

        expect:
        guard.ports == [Port.byType('produced', target, Nullability.NULLABLE)]
        coalesce.ports == guard.ports
    }

    def 'scalarElse renders the literal as the fallback operand'() {
        when:
        def rendered = crossing.scalarElse(CodeBlock.of('$S', 'fallback'))
                .render(singleInput(CodeBlock.of('$N', 'src'))).toString()

        then:
        0 * _

        expect:
        rendered == 'java.util.Objects.requireNonNullElse(src, "fallback")'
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

    private String rendered(final OperationSpec spec) {
        spec.codegen.render(singleInput(CodeBlock.of('$N', 'src'))).toString()
    }
}
