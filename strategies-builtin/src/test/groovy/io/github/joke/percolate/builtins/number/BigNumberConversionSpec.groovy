package io.github.joke.percolate.builtins.number

import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** The numbers that feed a BigInteger and a BigDecimal, only for a source that is a number. */
@Tag('unit')
class BigNumberConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror source = Mock()
    TypeMirror target = Mock()
    TypeMirror longType = Mock()
    TypeMirror doubleType = Mock()
    TypeMirror floatType = Mock()
    TypeMirror bigInteger = Mock()
    CodeContext inputs = Mock()
    BigNumberConversion conversion = new BigNumberConversion()

    def 'a goal without a source has no conversion'() {
        when:
        def rules = Steps.of(conversion.conversions(Goals.forTarget(target), ctx))

        then:
        0 * _

        expect:
        rules.empty
    }

    def 'another target has no conversion'() {
        def goal = Goals.demanding(TypeUse.nonNull(target), TypeUse.nonNull(source))

        when:
        def rules = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigInteger') >> false
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigDecimal') >> false
        0 * _

        expect:
        rules.empty
    }

    def 'another target gives an empty stream'() {
        when:
        def rules = Steps.unwrap(conversion.numberRules(TypeUse.nonNull(source), TypeUse.nonNull(target), ctx))

        then:
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigInteger') >> false
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigDecimal') >> false
        0 * _

        expect:
        rules.toList().empty
    }

    def 'the source of the goal is the value that is converted'() {
        def goal = Goals.demanding(TypeUse.nonNull(target), TypeUse.nonNull(source))

        when:
        def rules = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigInteger') >> true
        1 * ctx.kind { it.type.is(source) } >> TypeKind.INT
        1 * ctx.primitiveType(TypeKind.LONG) >> TypeUse.nonNull(longType)
        _ * longType.kind >> TypeKind.LONG
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        rules.size() == 1
    }

    def 'a source that is no number is declined, without a correction'() {
        when:
        def rules = Steps.of(conversion.numberRules(TypeUse.nonNull(source), TypeUse.nonNull(target), ctx))

        then:
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigInteger') >> true
        1 * ctx.kind { it.type.is(source) } >> TypeKind.DECLARED
        1 * ctx.qualifiedName { it.type.is(source) } >> 'java.lang.String'
        1 * ctx.simpleName { it.type.is(target) } >> 'BigInteger'
        1 * ctx.simpleName { it.type.is(source) } >> 'String'
        0 * _

        expect:
        rules == [Decline.of(
                'a number conversion', 'only the numbers of Java are converted to BigInteger, and String is none of them')]
    }

    def 'a source that is a number has the conversions of the target: BigInteger #integer'() {
        when:
        def rules = Steps.of(conversion.numberRules(TypeUse.nonNull(source), TypeUse.nonNull(target), ctx))

        then:
        1 * ctx.isType({ it.type.is(target) }, 'java.math.BigInteger') >> integer
        (integer ? 0 : 1) * ctx.isType({ it.type.is(target) }, 'java.math.BigDecimal') >> true
        1 * ctx.kind { it.type.is(source) } >> TypeKind.INT
        1 * ctx.primitiveType(TypeKind.LONG) >> TypeUse.nonNull(longType)
        (integer ? 0 : 1) * ctx.typeNamed('java.math.BigInteger') >> Optional.empty()
        (integer ? 0 : 1) * ctx.primitiveType(TypeKind.DOUBLE) >> TypeUse.nonNull(doubleType)
        (integer ? 0 : 1) * ctx.primitiveType(TypeKind.FLOAT) >> TypeUse.nonNull(floatType)
        _ * longType.kind >> TypeKind.LONG
        _ * doubleType.kind >> TypeKind.DOUBLE
        _ * floatType.kind >> TypeKind.FLOAT
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        rules.size() == count

        where:
        integer | count
        true    | 1
        false   | 3
    }

    def 'a number is a numeric primitive, char, a wrapper of one, or a BigInteger: #name'() {
        when:
        def number = conversion.isNumber(TypeUse.nonNull(source), ctx)

        then:
        1 * ctx.kind { it.type.is(source) } >> kind
        (kind in [TypeKind.DECLARED, TypeKind.BOOLEAN] ? 1 : 0) * ctx.qualifiedName { it.type.is(source) } >> name
        0 * _

        expect:
        number == expected

        where:
        kind              | name                   | expected
        TypeKind.BYTE     | 'byte'                 | true
        TypeKind.CHAR     | 'char'                 | true
        TypeKind.DOUBLE   | 'double'               | true
        TypeKind.BOOLEAN  | 'boolean'              | false
        TypeKind.DECLARED | 'java.lang.Integer'    | true
        TypeKind.DECLARED | 'java.lang.Character'  | true
        TypeKind.DECLARED | 'java.math.BigInteger' | true
        TypeKind.DECLARED | 'java.lang.Boolean'    | false
        TypeKind.DECLARED | 'java.math.BigDecimal' | false
        TypeKind.DECLARED | 'java.lang.Number'     | false
    }

    def 'a BigInteger comes from a long'() {
        when:
        def rules = Steps.of(conversion.integers(TypeUse.nonNull(target), ctx))
        def code = rules[0].codegen.render(inputs).toString()

        then:
        1 * ctx.primitiveType(TypeKind.LONG) >> TypeUse.nonNull(longType)
        1 * inputs.value() >> CodeBlock.of('value')
        _ * longType.kind >> TypeKind.LONG
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        rules*.premises*.type*.type == [[longType]]
        rules*.partial == [false]
        rules*.weight == [Weights.LAST_RESORT]
        rules[0].label.contains('→')
        code == 'java.math.BigInteger.valueOf(value)'
    }

    def 'a BigDecimal comes from a long, a double, a float and a BigInteger'() {
        when:
        def rules = Steps.of(conversion.decimals(TypeUse.nonNull(target), ctx))
        def code = rules.collect { it.codegen.render(inputs).toString() }

        then:
        1 * ctx.primitiveType(TypeKind.LONG) >> TypeUse.nonNull(longType)
        1 * ctx.typeNamed('java.math.BigInteger') >> Optional.of(TypeUse.nonNull(bigInteger))
        1 * ctx.primitiveType(TypeKind.DOUBLE) >> TypeUse.nonNull(doubleType)
        1 * ctx.primitiveType(TypeKind.FLOAT) >> TypeUse.nonNull(floatType)
        4 * inputs.value() >> CodeBlock.of('value')
        _ * longType.kind >> TypeKind.LONG
        _ * bigInteger.kind >> TypeKind.INT
        _ * doubleType.kind >> TypeKind.DOUBLE
        _ * floatType.kind >> TypeKind.FLOAT
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        rules*.premises*.type*.type == [[longType], [doubleType], [floatType], [bigInteger]]
        rules*.partial == [false, true, true, false]
        rules*.weight == [Weights.LAST_RESORT] * 4
        rules*.label.every { it.contains('→') }
        code == [
                'java.math.BigDecimal.valueOf(value)',
                'java.math.BigDecimal.valueOf(value)',
                'new java.math.BigDecimal(java.lang.Float.toString(value))',
                'new java.math.BigDecimal(value)',
        ]
    }
}
