package io.github.joke.percolate.spi.builtins.number

import io.github.joke.percolate.spi.builtins.test.Steps
import io.github.joke.percolate.Ambient
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Decline
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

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
    TypeElement bigIntegerElement = Mock()
    IncomingValues inputs = Mock()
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
        1 * ctx.isType(target, 'java.math.BigInteger') >> false
        1 * ctx.isType(target, 'java.math.BigDecimal') >> false
        0 * _

        expect:
        rules.empty
    }

    def 'another target gives an empty stream'() {
        when:
        def rules = Steps.unwrap(conversion.numberRules(source, target, ctx))

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> false
        1 * ctx.isType(target, 'java.math.BigDecimal') >> false
        0 * _

        expect:
        rules.toList().empty
    }

    def 'the source of the goal is the value that is converted'() {
        def goal = Goals.demanding(TypeUse.nonNull(target), TypeUse.nonNull(source))

        when:
        def rules = Steps.of(conversion.conversions(goal, ctx))

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> true
        1 * ctx.kind(source) >> TypeKind.INT
        1 * ctx.callableMethods() >> null
        1 * ctx.primitiveType(TypeKind.LONG) >> longType
        _ * longType.kind >> TypeKind.LONG
        _ * target.kind >> TypeKind.INT
        0 * _

        expect:
        rules.size() == 1
    }

    def 'a source that is no number is declined, without a correction'() {
        when:
        def rules = Steps.of(conversion.numberRules(source, target, ctx))

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> true
        1 * ctx.callableMethods() >> null
        1 * ctx.kind(source) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(source) >> 'java.lang.String'
        1 * ctx.simpleName(target) >> 'BigInteger'
        1 * ctx.simpleName(source) >> 'String'
        0 * _

        expect:
        rules == [Decline.of(
                'a number conversion', 'only the numbers of Java are converted to BigInteger, and String is none of them')]
    }

    def 'a method of the author for the pair stops the conversion'() {
        CallableMethods methods = Mock()
        ExecutableElement element = Mock()
        VariableElement parameter = Mock()
        def method = new ResolvedMethod(element, target, [source], [])

        when:
        def rules = Steps.of(conversion.numberRules(source, target, ctx))

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> false
        1 * ctx.isType(target, 'java.math.BigDecimal') >> true
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(target) >> Stream.of(new MethodCandidate(method, Mock(Receiver)))
        1 * ctx.isAssignable(target, target) >> true
        1 * element.parameters >> [parameter]
        1 * parameter.getAnnotation(Ambient) >> null
        1 * ctx.isAssignable(source, source) >> true
        0 * _

        expect:
        rules.empty
    }

    def 'a source that is a number has the conversions of the target: BigInteger #integer'() {
        when:
        def rules = Steps.of(conversion.numberRules(source, target, ctx))

        then:
        1 * ctx.isType(target, 'java.math.BigInteger') >> integer
        (integer ? 0 : 1) * ctx.isType(target, 'java.math.BigDecimal') >> true
        1 * ctx.kind(source) >> TypeKind.INT
        1 * ctx.callableMethods() >> null
        1 * ctx.primitiveType(TypeKind.LONG) >> longType
        (integer ? 0 : 1) * ctx.typeElementNamed('java.math.BigInteger') >> null
        (integer ? 0 : 1) * ctx.primitiveType(TypeKind.DOUBLE) >> doubleType
        (integer ? 0 : 1) * ctx.primitiveType(TypeKind.FLOAT) >> floatType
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
        def number = conversion.isNumber(source, ctx)

        then:
        1 * ctx.kind(source) >> kind
        (kind in [TypeKind.DECLARED, TypeKind.BOOLEAN] ? 1 : 0) * ctx.qualifiedName(source) >> name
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
        def rules = Steps.of(conversion.integers(target, ctx))
        def code = rules[0].codegen.render(inputs).toString()

        then:
        1 * ctx.primitiveType(TypeKind.LONG) >> longType
        1 * inputs.single() >> CodeBlock.of('value')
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
        def rules = Steps.of(conversion.decimals(target, ctx))
        def code = rules.collect { it.codegen.render(inputs).toString() }

        then:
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
