package io.github.joke.percolate.builtins.primitive

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.test.Steps

import javax.lang.model.type.TypeVisitor
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.lib.javapoet.TypeName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link WidenPrimitive} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): the widening lattice is driven entirely by stubbed seam questions
 * ({@code kind}/{@code primitiveType}) over opaque {@link TypeMirror} tokens. No javac.
 */
@Tag('unit')
class WidenPrimitiveSpec extends Specification {

    ResolveCtx ctx = Mock()
    WidenPrimitive widenPrimitive = new WidenPrimitive()

    def 'widens a numeric target from each strictly-narrower primitive, one unary operation each'() {
        TypeMirror longType = Mock()
        TypeMirror byteType = Mock()
        TypeMirror shortType = Mock()
        TypeMirror charType = Mock()
        TypeMirror intType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(longType), ctx))

        then:
        1 * ctx.kind { it.type.is(longType) } >> TypeKind.LONG
        1 * ctx.primitiveType(TypeKind.BYTE) >> TypeUse.nonNull(byteType)
        1 * ctx.primitiveType(TypeKind.SHORT) >> TypeUse.nonNull(shortType)
        1 * ctx.primitiveType(TypeKind.CHAR) >> TypeUse.nonNull(charType)
        1 * ctx.primitiveType(TypeKind.INT) >> TypeUse.nonNull(intType)
        1 * byteType.kind >> TypeKind.BYTE
        1 * byteType.toString() >> 'byte'
        1 * shortType.kind >> TypeKind.SHORT
        1 * shortType.toString() >> 'short'
        1 * charType.kind >> TypeKind.CHAR
        1 * charType.toString() >> 'char'
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        4 * longType.kind >> TypeKind.LONG
        4 * longType.toString() >> 'long'
        0 * _

        expect:
        specs.size() == 4
        specs.every { it.kind == Rule.Kind.CONVERT }
        specs.every { it.weight == Weights.STEP }
        specs.every { it.premises.size() == 1 && it.premises[0].name == 'value' && it.premises[0].type.nullness == Nullability.NON_NULL }
        specs.every { it.premises.size() == 1 }
        [byteType, shortType, charType, intType].every { input -> specs.count { it.premises[0].type.type.is(input) } == 1 }
    }

    def 'each widening carries a typed label using the glyph arrow'() {
        TypeMirror longType = Mock()
        TypeMirror byteType = Mock()
        TypeMirror shortType = Mock()
        TypeMirror charType = Mock()
        TypeMirror intType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(longType), ctx))

        then:
        1 * ctx.kind { it.type.is(longType) } >> TypeKind.LONG
        1 * ctx.primitiveType(TypeKind.BYTE) >> TypeUse.nonNull(byteType)
        1 * ctx.primitiveType(TypeKind.SHORT) >> TypeUse.nonNull(shortType)
        1 * ctx.primitiveType(TypeKind.CHAR) >> TypeUse.nonNull(charType)
        1 * ctx.primitiveType(TypeKind.INT) >> TypeUse.nonNull(intType)
        1 * byteType.kind >> TypeKind.BYTE
        1 * byteType.toString() >> 'byte'
        1 * shortType.kind >> TypeKind.SHORT
        1 * shortType.toString() >> 'short'
        1 * charType.kind >> TypeKind.CHAR
        1 * charType.toString() >> 'char'
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        4 * longType.kind >> TypeKind.LONG
        4 * longType.toString() >> 'long'
        0 * _

        expect:
        (specs*.label as Set) == ['byte→long', 'short→long', 'char→long', 'int→long'] as Set
    }

    def 'includes the precision-losing long-to-double IEEE leg'() {
        TypeMirror doubleType = Mock()
        TypeMirror byteType = Mock()
        TypeMirror shortType = Mock()
        TypeMirror charType = Mock()
        TypeMirror intType = Mock()
        TypeMirror longType = Mock()
        TypeMirror floatType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(doubleType), ctx))

        then:
        1 * ctx.kind { it.type.is(doubleType) } >> TypeKind.DOUBLE
        1 * ctx.primitiveType(TypeKind.BYTE) >> TypeUse.nonNull(byteType)
        1 * ctx.primitiveType(TypeKind.SHORT) >> TypeUse.nonNull(shortType)
        1 * ctx.primitiveType(TypeKind.CHAR) >> TypeUse.nonNull(charType)
        1 * ctx.primitiveType(TypeKind.INT) >> TypeUse.nonNull(intType)
        1 * ctx.primitiveType(TypeKind.LONG) >> TypeUse.nonNull(longType)
        1 * ctx.primitiveType(TypeKind.FLOAT) >> TypeUse.nonNull(floatType)
        1 * byteType.kind >> TypeKind.BYTE
        1 * byteType.toString() >> 'byte'
        1 * shortType.kind >> TypeKind.SHORT
        1 * shortType.toString() >> 'short'
        1 * charType.kind >> TypeKind.CHAR
        1 * charType.toString() >> 'char'
        1 * intType.kind >> TypeKind.INT
        1 * intType.toString() >> 'int'
        1 * longType.kind >> TypeKind.LONG
        1 * longType.toString() >> 'long'
        1 * floatType.kind >> TypeKind.FLOAT
        1 * floatType.toString() >> 'float'
        6 * doubleType.kind >> TypeKind.DOUBLE
        6 * doubleType.toString() >> 'double'
        0 * _

        expect:
        specs.any { it.premises[0].type.type.is(longType) }
    }

    def 'does not widen from a wider source (no narrowing)'() {
        TypeMirror intType = Mock()
        TypeMirror byteType = Mock()
        TypeMirror shortType = Mock()
        TypeMirror charType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(intType), ctx))

        then:
        1 * ctx.kind { it.type.is(intType) } >> TypeKind.INT
        1 * ctx.primitiveType(TypeKind.BYTE) >> TypeUse.nonNull(byteType)
        1 * ctx.primitiveType(TypeKind.SHORT) >> TypeUse.nonNull(shortType)
        1 * ctx.primitiveType(TypeKind.CHAR) >> TypeUse.nonNull(charType)
        1 * byteType.kind >> TypeKind.BYTE
        1 * byteType.toString() >> 'byte'
        1 * shortType.kind >> TypeKind.SHORT
        1 * shortType.toString() >> 'short'
        1 * charType.kind >> TypeKind.CHAR
        1 * charType.toString() >> 'char'
        3 * intType.kind >> TypeKind.INT
        3 * intType.toString() >> 'int'
        0 * _

        expect:
        specs.size() == 3
        [byteType, shortType, charType].every { input -> specs.count { it.premises[0].type.type.is(input) } == 1 }
    }

    def 'returns empty for a boolean target (no widening)'() {
        TypeMirror booleanType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(booleanType), ctx))

        then:
        1 * ctx.kind { it.type.is(booleanType) } >> TypeKind.BOOLEAN
        0 * _

        expect:
        specs.empty
    }

    def 'returns empty for a wrapper/reference target'() {
        TypeMirror integerType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(integerType), ctx))

        then:
        1 * ctx.kind { it.type.is(integerType) } >> TypeKind.DECLARED
        0 * _

        expect:
        specs.empty
    }

    def 'wideningStep consumes the from-primitive, weighted STEP, labeled with the glyph arrow'() {
        TypeMirror longType = Mock()
        TypeMirror intType = Mock()

        when:
        def rule = Steps.unwrap(widenPrimitive.wideningStep(TypeUse.nonNull(intType), TypeUse.nonNull(longType)))
        def rendered = rule.codegen.render(singleInput(CodeBlock.of('$N', 'n'))).toString()

        then:
        1 * intType.kind
        1 * intType.toString() >> 'int'
        1 * longType.kind
        1 * longType.toString() >> 'long'
        1 * longType.accept({ it instanceof TypeVisitor }, null) >> TypeName.LONG
        0 * _

        expect:
        rule.premises[0].type.type.is(intType)
        rule.weight == Weights.STEP
        rule.label == 'int→long'
        rendered == '(long) n'
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
