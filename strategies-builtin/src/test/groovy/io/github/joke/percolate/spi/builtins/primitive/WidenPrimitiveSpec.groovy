package io.github.joke.percolate.spi.builtins.primitive

import io.github.joke.percolate.spi.builtins.test.Steps
import io.github.joke.percolate.Ambient
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.TextForm
import io.github.joke.percolate.spi.TypeUse

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeVisitor
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.lib.javapoet.TypeName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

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
        1 * ctx.kind(longType) >> TypeKind.LONG
        1 * ctx.primitiveType(TypeKind.BYTE) >> byteType
        1 * ctx.primitiveType(TypeKind.SHORT) >> shortType
        1 * ctx.primitiveType(TypeKind.CHAR) >> charType
        1 * ctx.primitiveType(TypeKind.INT) >> intType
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
        1 * ctx.kind(longType) >> TypeKind.LONG
        1 * ctx.primitiveType(TypeKind.BYTE) >> byteType
        1 * ctx.primitiveType(TypeKind.SHORT) >> shortType
        1 * ctx.primitiveType(TypeKind.CHAR) >> charType
        1 * ctx.primitiveType(TypeKind.INT) >> intType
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
        1 * ctx.kind(doubleType) >> TypeKind.DOUBLE
        1 * ctx.primitiveType(TypeKind.BYTE) >> byteType
        1 * ctx.primitiveType(TypeKind.SHORT) >> shortType
        1 * ctx.primitiveType(TypeKind.CHAR) >> charType
        1 * ctx.primitiveType(TypeKind.INT) >> intType
        1 * ctx.primitiveType(TypeKind.LONG) >> longType
        1 * ctx.primitiveType(TypeKind.FLOAT) >> floatType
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
        1 * ctx.kind(intType) >> TypeKind.INT
        1 * ctx.primitiveType(TypeKind.BYTE) >> byteType
        1 * ctx.primitiveType(TypeKind.SHORT) >> shortType
        1 * ctx.primitiveType(TypeKind.CHAR) >> charType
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
        1 * ctx.kind(booleanType) >> TypeKind.BOOLEAN
        0 * _

        expect:
        specs.empty
    }

    def 'returns empty for a wrapper/reference target'() {
        TypeMirror integerType = Mock()

        when:
        def specs = Steps.of(widenPrimitive.conversions(Goals.forTarget(integerType), ctx))

        then:
        1 * ctx.kind(integerType) >> TypeKind.DECLARED
        0 * _

        expect:
        specs.empty
    }

    def 'wideningStep consumes the from-primitive, weighted STEP, labeled with the glyph arrow'() {
        TypeMirror longType = Mock()
        TypeMirror intType = Mock()

        when:
        def rule = Steps.unwrap(widenPrimitive.wideningStep(intType, longType))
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

    def 'a narrower primitive that no method gives is not widened from a text that has no parse'() {
        TypeMirror string = Mock()
        TypeMirror shortType = Mock()
        TypeMirror byteType = Mock()
        TextForm first = Mock()
        TextForm second = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(shortType), TypeUse.nonNull(string))

        when:
        def rules = Steps.of(widenPrimitive.conversions(goal, ctx))

        then:
        1 * ctx.kind(shortType) >> TypeKind.SHORT
        1 * ctx.primitiveType(TypeKind.BYTE) >> byteType
        1 * ctx.isType(string, 'java.lang.String') >> true
        2 * ctx.callableMethods() >> null
        1 * ctx.textFormsOf(shortType) >> [first, second]
        0 * _

        expect:
        rules.empty
    }

    def 'a widening stays if the source is no text or the target is parsed: text #text'() {
        TypeMirror source = Mock()
        TypeMirror shortType = Mock()
        TypeMirror byteType = Mock()
        TextForm form = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(shortType), TypeUse.nonNull(source))

        when:
        def replaces = widenPrimitive.replacesParse(goal, byteType, ctx)

        then:
        1 * ctx.isType(source, 'java.lang.String') >> text
        (text ? 2 : 0) * ctx.callableMethods() >> null
        (text ? 1 : 0) * ctx.textFormsOf(shortType) >> [form]
        0 * _

        expect:
        !replaces

        where:
        text << [true, false]
    }

    def 'a method of the author for the pair replaces no parse with a narrower one'() {
        TypeMirror string = Mock()
        TypeMirror shortType = Mock()
        TypeMirror byteType = Mock()
        CallableMethods methods = Mock()
        ExecutableElement element = Mock()
        VariableElement parameter = Mock()
        def method = new ResolvedMethod(element, shortType, [string], [])
        def goal = Goals.demanding(TypeUse.nonNull(shortType), TypeUse.nonNull(string))

        when:
        def replaces = widenPrimitive.replacesParse(goal, byteType, ctx)

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        2 * ctx.callableMethods() >> methods
        1 * methods.producing(byteType) >> Stream.empty()
        1 * methods.producing(shortType) >> Stream.of(new MethodCandidate(method, Mock(Receiver)))
        1 * ctx.isAssignable(shortType, shortType) >> true
        1 * element.parameters >> [parameter]
        1 * parameter.getAnnotation(Ambient) >> null
        1 * ctx.isAssignable(string, string) >> true
        0 * _

        expect:
        replaces
    }

    def 'a widening of a value that a method gives stays'() {
        TypeMirror string = Mock()
        TypeMirror shortType = Mock()
        TypeMirror byteType = Mock()
        CallableMethods methods = Mock()
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, byteType, [string], [])
        def goal = Goals.demanding(TypeUse.nonNull(shortType), TypeUse.nonNull(string))

        when:
        def replaces = widenPrimitive.replacesParse(goal, byteType, ctx)

        then:
        1 * ctx.isType(string, 'java.lang.String') >> true
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(byteType) >> Stream.of(new MethodCandidate(method, Mock(Receiver)))
        0 * _

        expect:
        !replaces
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
