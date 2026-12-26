package io.github.joke.percolate.spi.builtins.number

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** The numbers that feed a BigInteger and a BigDecimal. */
@Tag('unit')
class BigNumberConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()
    TypeMirror longType = Mock()
    TypeMirror doubleType = Mock()
    TypeMirror floatType = Mock()
    TypeMirror bigInteger = Mock()
    TypeElement bigIntegerElement = Mock()
    IncomingValues inputs = Mock()
    BigNumberConversion conversion = new BigNumberConversion()

    def 'another target has no conversion'() {
        when:
        def steps = conversion.conversions(target, ctx).toList()

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> false
        1 * ctx.isType(target, 'java.math.BigDecimal') >> false
        0 * _

        expect:
        steps.empty
    }

    def 'a BigInteger comes from a long'() {
        when:
        def steps = conversion.conversions(target, ctx).toList()
        def code = steps[0].codegen.render(inputs).toString()

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> true
        1 * ctx.primitiveType(TypeKind.LONG) >> longType
        1 * inputs.single() >> CodeBlock.of('value')
        _ * longType.kind >> TypeKind.LONG
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        steps*.inputType == [longType]
        steps*.partial == [false]
        steps*.weight == [Weights.LAST_RESORT]
        steps[0].label.contains('→')
        code == 'java.math.BigInteger.valueOf(value)'
    }

    def 'a BigDecimal comes from a long, a double, a float and a BigInteger'() {
        when:
        def steps = conversion.conversions(target, ctx).toList()
        def code = steps.collect { it.codegen.render(inputs).toString() }

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> false
        1 * ctx.isType(target, 'java.math.BigDecimal') >> true
        1 * ctx.primitiveType(TypeKind.LONG) >> longType
        1 * ctx.typeElementNamed('java.math.BigInteger') >> bigIntegerElement
        1 * bigIntegerElement.asType() >> bigInteger
        1 * ctx.primitiveType(TypeKind.DOUBLE) >> doubleType
        1 * ctx.primitiveType(TypeKind.FLOAT) >> floatType
        4 * inputs.single() >> CodeBlock.of('value')
        _ * longType.kind >> TypeKind.LONG
        _ * bigInteger.kind >> TypeKind.INT
        _ * doubleType.kind >> TypeKind.DOUBLE
        _ * floatType.kind >> TypeKind.FLOAT
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        steps*.inputType == [longType, doubleType, floatType, bigInteger]
        steps*.partial == [false, true, true, false]
        steps*.weight == [Weights.LAST_RESORT] * 4
        steps*.label.every { it.contains('→') }
        code == [
                'java.math.BigDecimal.valueOf(value)',
                'java.math.BigDecimal.valueOf(value)',
                'new java.math.BigDecimal(java.lang.Float.toString(value))',
                'new java.math.BigDecimal(value)',
        ]
    }
}
