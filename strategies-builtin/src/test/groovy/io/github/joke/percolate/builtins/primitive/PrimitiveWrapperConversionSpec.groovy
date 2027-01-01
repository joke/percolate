package io.github.joke.percolate.builtins.primitive

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.Labels
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/**
 * {@link PrimitiveWrapperConversion} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): boxing/unboxing/rejection is driven entirely by stubbed seam questions
 * over opaque {@link TypeMirror} tokens. No javac.
 */
@Tag('unit')
class PrimitiveWrapperConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    PrimitiveWrapperConversion primitiveWrapperConversion = new PrimitiveWrapperConversion()

    def 'boxes a wrapper target by consuming its primitive, one unary operation'() {
        TypeMirror integerType = Mock()
        TypeElement integerElement = Mock()
        TypeMirror intType = Mock()

        when:
        def specs = Steps.of(primitiveWrapperConversion.conversions(Goals.forTarget(integerType), ctx))

        then:
        1 * ctx.isPrimitive { it.type.is(integerType) } >> false
        1 * ctx.asTypeElement { it.type.is(integerType) } >> Optional.of(integerElement)
        1 * integerElement.qualifiedName >> nameOf('java.lang.Integer')
        1 * ctx.unboxed { it.type.is(integerType) } >> TypeUse.nonNull(intType)
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        1 * integerType.kind
        1 * integerType.toString() >> 'java.lang.Integer'
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.codegen.form() == Codegen.Form.EXPRESSION
        spec.premises.size() == 1
        spec.premises[0].type.type.is(intType)
        spec.premises[0].type.nullness == Nullability.NON_NULL
        spec.kind == Rule.Kind.CONVERT
        spec.weight == Weights.STEP
    }

    def 'unboxes a primitive target by consuming its wrapper, one unary operation'() {
        TypeMirror intType = Mock()
        TypeMirror integerType = Mock()

        when:
        def specs = Steps.of(primitiveWrapperConversion.conversions(Goals.forTarget(intType), ctx))

        then:
        1 * ctx.isPrimitive { it.type.is(intType) } >> true
        1 * ctx.boxed { it.type.is(intType) } >> TypeUse.nonNull(integerType)
        1 * ctx.kind { it.type.is(intType) } >> TypeKind.INT
        1 * integerType.kind
        1 * integerType.toString() >> 'java.lang.Integer'
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.premises.size() == 1
        spec.premises[0].type.type.is(integerType)
        spec.weight == Weights.STEP
    }

    def 'returns empty for a non-wrapper, non-primitive target'() {
        TypeMirror stringType = Mock()
        TypeElement stringElement = Mock()

        when:
        def specs = Steps.of(primitiveWrapperConversion.conversions(Goals.forTarget(stringType), ctx))

        then:
        1 * ctx.isPrimitive { it.type.is(stringType) } >> false
        1 * ctx.asTypeElement { it.type.is(stringType) } >> Optional.of(stringElement)
        1 * stringElement.qualifiedName >> nameOf('java.lang.String')
        0 * _

        expect:
        specs.empty
    }

    def 'box renders a $T.valueOf(...) call and carries the given primitive as its input'() {
        TypeMirror wrapperTarget = Mock()
        TypeMirror primitive = Mock()

        when:
        def step = Steps.unwrap(primitiveWrapperConversion.box(TypeUse.nonNull(wrapperTarget), TypeUse.nonNull(primitive)))
        def rendered = step.codegen.render(singleInput(CodeBlock.of('$N', 'i'))).toString()

        then:
        // JavaPoet resolves the $T wrapper through the mirror's own visitor.
        1 * wrapperTarget.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'Integer')
        1 * primitive.kind
        1 * primitive.toString() >> 'int'
        1 * wrapperTarget.kind
        1 * wrapperTarget.toString() >> 'Integer'
        0 * _

        expect:
        step.premises[0].type.type.is(primitive)
        step.weight == Weights.STEP
        step.label == 'int' + Labels.ARROW + 'Integer'
        rendered == 'java.lang.Integer.valueOf(i)'
    }

    def 'unbox picks the accessor named after the primitive kind and renders a chained call'() {
        TypeMirror primitiveTarget = Mock()
        TypeMirror wrapper = Mock()

        when:
        def step = Steps.unwrap(primitiveWrapperConversion.unbox(TypeUse.nonNull(primitiveTarget), ctx))
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'w')))).toString()

        then:
        1 * ctx.boxed { it.type.is(primitiveTarget) } >> TypeUse.nonNull(wrapper)
        1 * ctx.kind { it.type.is(primitiveTarget) } >> TypeKind.LONG
        1 * wrapper.kind
        1 * wrapper.toString() >> 'Long'
        1 * primitiveTarget.kind >> TypeKind.LONG
        1 * primitiveTarget.toString() >> 'long'
        0 * _

        expect:
        step.premises[0].type.type.is(wrapper)
        step.weight == Weights.STEP
        step.label == 'Long' + Labels.ARROW + 'long'
        rendered == 'w.longValue()\n'
    }

    // The accessor table covers every primitive kind; a kind outside it is a broken seam answer, not a silent no-op.
    def 'unbox refuses a target kind that has no unboxing accessor'() {
        TypeMirror primitiveTarget = Mock()
        TypeMirror wrapper = Mock()

        when:
        primitiveWrapperConversion.unbox(TypeUse.nonNull(primitiveTarget), ctx)

        then:
        1 * ctx.boxed { it.type.is(primitiveTarget) } >> TypeUse.nonNull(wrapper)
        1 * ctx.kind { it.type.is(primitiveTarget) } >> TypeKind.DECLARED
        thrown(NullPointerException)
        0 * _
    }

    // The wrapper allow-list is what stops an arbitrary declared type from being unboxed into a plan.
    def 'unboxedOrNull consults the wrapper allow-list, not merely the seam\'s unboxed answer'() {
        TypeMirror stringType = Mock()
        TypeElement stringElement = Mock()

        when:
        def unboxed = primitiveWrapperConversion.unboxedOrNull(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(stringType) } >> Optional.of(stringElement)
        1 * stringElement.qualifiedName >> nameOf('java.lang.String')
        0 * _

        expect:
        unboxed == null
    }

    def 'unboxedOrNull returns null when the target is not a declared type at all'() {
        TypeMirror target = Mock()

        when:
        def unboxed = primitiveWrapperConversion.unboxedOrNull(TypeUse.nonNull(target), ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(target) } >> Optional.empty()
        0 * _

        expect:
        unboxed == null
    }

    def 'unboxedOrNull returns null for a declared, non-wrapper type'() {
        TypeMirror target = Mock()
        TypeElement element = Mock()

        when:
        def unboxed = primitiveWrapperConversion.unboxedOrNull(TypeUse.nonNull(target), ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(target) } >> Optional.of(element)
        1 * element.qualifiedName >> nameOf('java.lang.String')
        0 * _

        expect:
        unboxed == null
    }

    def 'unboxedOrNull returns the unboxed primitive for a wrapper type'() {
        TypeMirror target = Mock()
        TypeElement element = Mock()
        TypeMirror primitive = Mock()

        when:
        def unboxed = primitiveWrapperConversion.unboxedOrNull(TypeUse.nonNull(target), ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(target) } >> Optional.of(element)
        1 * element.qualifiedName >> nameOf('java.lang.Integer')
        1 * ctx.unboxed { it.type.is(target) } >> TypeUse.nonNull(primitive)
        0 * _

        expect:
        unboxed.type.is(primitive)
    }

    def 'conversions dispatches a primitive target to a single unbox step'() {
        TypeMirror intType = Mock()
        TypeMirror integerType = Mock()

        when:
        def steps = Steps.of(primitiveWrapperConversion.steps(TypeUse.nonNull(intType), ctx))

        then:
        1 * ctx.isPrimitive { it.type.is(intType) } >> true
        1 * ctx.boxed { it.type.is(intType) } >> TypeUse.nonNull(integerType)
        1 * ctx.kind { it.type.is(intType) } >> TypeKind.INT
        1 * integerType.kind
        1 * integerType.toString() >> 'java.lang.Integer'
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        0 * _

        expect:
        steps.size() == 1
        steps[0].premises[0].type.type.is(integerType)
    }

    def 'conversions dispatches a non-primitive, non-wrapper target to an empty stream'() {
        TypeMirror stringType = Mock()
        TypeElement stringElement = Mock()

        when:
        def steps = Steps.of(primitiveWrapperConversion.steps(TypeUse.nonNull(stringType), ctx))

        then:
        1 * ctx.isPrimitive { it.type.is(stringType) } >> false
        1 * ctx.asTypeElement { it.type.is(stringType) } >> Optional.of(stringElement)
        1 * stringElement.qualifiedName >> nameOf('java.lang.String')
        0 * _

        expect:
        steps.empty
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
