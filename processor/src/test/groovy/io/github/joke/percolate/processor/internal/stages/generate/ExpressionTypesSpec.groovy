package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.CodeContext
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The type that the compiler gives to an expression, compared with the declared one.
 */
@Tag('unit')
class ExpressionTypesSpec extends Specification {

    static final TypeUse A = type('A')
    static final TypeUse T = type('T')

    static final Codegen JOIN = { CodeContext code -> CodeBlock.of('f($L)', code.value()) } as Codegen

    static final Codegen CREATE = Codegen.inferred(JOIN)

    ResolveCtx ctx = Mock()
    @Subject
    ExpressionTypes types = new ExpressionTypes(ctx)

    static Expr leaf(final String name, final TypeUse use = A) {
        new Expr(use, name, Optional.empty())
    }

    static Expr step(final String name, final Rule rule, final List<Expr> operands, final Expr.Body body = null) {
        new Expr(T, name, Optional.of(new Expr.Step(rule, operands, body == null ? [] : [body])))
    }

    static Rule unary(final Codegen codegen = JOIN, final TypeUse use = A) {
        Rule.of(Rule.Kind.CONVERT, 'u', 1, codegen, Premise.from(use))
    }

    static Rule binary() {
        Rule.of(Rule.Kind.CONVERT, 'b', 1, JOIN, Premise.from('left', A), Premise.from('right', A))
    }

    def 'the actual type of a call is the return type of its method, else the type of the value'() {
        def method = FakeElements.method('m', FakeType.declared('Sub'))
        def called = step('r', unary().calling(call(method)), [leaf('x')])

        when:
        def actual = types.actualType(called)
        def plain = types.actualType(leaf('x'))

        then:
        0 * _

        expect:
        actual == method.returnType
        plain == A.type
        types.typeOf(called) == T.type
    }

    def 'an expression of the type #actual is cast to a declared type: #expected'() {
        TypeUse declared = type('T')
        TypeUse from = type(actual)

        when:
        def other = types.isOtherType(from.type, declared.type)

        then:
        1 * ctx.isSameType(from.type, declared.type) >> same
        asked * ctx.isDeclared(declared.type) >> isDeclared
        arrays * ctx.isArray(declared.type) >> isArray
        primitives * ctx.isPrimitive(from.type) >> isPrimitive
        boxes * ctx.boxed(from.type) >> declared.type
        boxes * ctx.isSameType(declared.type, declared.type) >> isBox
        0 * _

        expect:
        other == expected

        where:
        actual | same  | asked | isDeclared | arrays | isArray | primitives | isPrimitive | boxes | isBox | expected
        'T'    | true  | 0     | false      | 0      | false   | 0          | false       | 0     | false | false
        'W'    | false | 1     | false      | 1      | false   | 0          | false       | 0     | false | false
        'Sub'  | false | 1     | true       | 0      | false   | 1          | false       | 0     | false | true
        'Sub'  | false | 1     | false      | 1      | true    | 1          | false       | 0     | false | true
        'int'  | false | 1     | true       | 0      | false   | 1          | true        | 1     | true  | false
        'int'  | false | 1     | true       | 0      | false   | 1          | true        | 1     | false | true
    }

    def 'a step passes its input on only if it has one input of the same type'() {
        def operand = leaf('x', type('Sub'))
        def single = new Expr.Step(unary(JOIN, T), [operand], [])
        def two = new Expr.Step(binary(), [operand, operand], [])
        def result = T.type

        when:
        def passed = types.passedOn(single, result)
        def many = types.passedOn(two, result)

        then:
        1 * ctx.isSameType(T.type, result) >> true
        0 * _

        expect:
        passed == Optional.of(operand.type.type)
        many.empty
    }

    def 'the type of an inferred code is found from its place, which matters for a reference type: #name'() {
        def value = step('r', unary(codegen), [leaf('x')])

        when:
        def inferred = types.isInferred(value, A.type)

        then:
        asked * ctx.isDeclared(A.type) >> declared
        arrays * ctx.isArray(A.type) >> array
        0 * _

        expect:
        inferred == expected

        where:
        name            | codegen | asked | declared | arrays | array | expected
        'a class'       | CREATE  | 1     | true     | 0      | false | true
        'an array'      | CREATE  | 1     | false    | 1      | true  | true
        'a primitive'   | CREATE  | 1     | false    | 1      | false | false
        'an expression' | JOIN    | 0     | false    | 0      | false | false
    }

    def 'the code alone decides: a list whose code is an expression gets no question about its type'() {
        TypeUse list = type('java.util.List')
        def value = new Expr(list, 'r', Optional.of(new Expr.Step(unary(), [leaf('x')], [])))

        when:
        def inferred = types.isInferred(value, list.type)

        then:
        0 * _

        expect:
        !inferred
    }

    def 'a value without a step has a type of its own'() {
        when:
        def inferred = types.isInferred(leaf('x'), A.type)

        then:
        0 * _

        expect:
        !inferred
    }

    def 'a step gives its operand back if both have one type: #same'() {
        def operand = leaf('x')
        def result = step('r', unary(), [operand])

        when:
        def givesBack = types.givesBack(result, result.step.get())

        then:
        1 * ctx.isSameType(T.type, A.type) >> same
        0 * _

        expect:
        givesBack == same

        where:
        same << [true, false]
    }

    def 'a step that maps a value to a copy of itself and gives it back is inferred, too: #same'() {
        def copy = step('c', unary(CREATE), [leaf('element')])
        def outer = step('r', unary(), [leaf('x')], new Expr.Body(Optional.of(leaf('element')), copy))

        when:
        def result = types.infers(outer, outer.step.get())

        then:
        1 * ctx.isSameType(T.type, A.type) >> true
        1 * ctx.isDeclared(T.type) >> true
        1 * ctx.isSameType(A.type, T.type) >> same
        0 * _

        expect:
        result == same

        where:
        same << [true, false]
    }

    def 'a copy has a type of its own, so its step passes nothing on'() {
        def rule = Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(T))

        when:
        def passed = types.passedOn(new Expr.Step(rule, [leaf('x')], []), T.type)

        then:
        0 * _

        expect:
        passed.empty
    }
}
