package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.spi.Modifiability
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.OperationCodegen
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

    static final OperationCodegen JOIN = { IncomingValues values ->
        CodeBlock.of('f($L)', values.byGroupPosition(0))
    } as OperationCodegen

    ResolveCtx ctx = Mock()
    @Subject
    ExpressionTypes types = new ExpressionTypes(ctx)

    static Expr leaf(final String name, final TypeUse use = A) {
        new Expr(use, name, Optional.empty())
    }

    static Expr step(final String name, final Rule rule, final List<Expr> operands, final Expr.Body body = null) {
        new Expr(T, name, Optional.of(new Expr.Step(rule, operands, body == null ? [] : [body])))
    }

    static Rule unary(final OperationCodegen codegen = JOIN, final TypeUse use = A) {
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

    def 'a copy of a value is cast where its type is not the declared one: declared type #declared'() {
        def rule = Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(A))
        def copy = step('r', rule, [leaf('x')])

        when:
        def result = types.isCopy(copy, A.type)

        then:
        1 * ctx.isDeclared(A.type) >> declared
        0 * _

        expect:
        result == declared

        where:
        declared << [true, false]
    }

    def 'one value in a new collection is a copy: #name'() {
        def rule = Rule.of(Rule.Kind.WRAP, 'wrap', 1, JOIN, Premise.from(A))
        def wrap = step('r', rule, [leaf('x')])

        when:
        def result = types.makesCopy(wrap, wrap.step.get())

        then:
        1 * ctx.isList(T.type) >> list
        (list ? 0 : 1) * ctx.isSet(T.type) >> set
        0 * _

        expect:
        result == expected

        where:
        name       | list  | set   | expected
        'a List'   | true  | false | true
        'a Set'    | false | true  | true
        'no class' | false | false | false
    }

    def 'a step that wraps nothing makes no new collection'() {
        def converted = step('r', unary(), [leaf('x')])

        when:
        def result = types.isNewCollection(converted, converted.step.get())

        then:
        0 * _

        expect:
        !result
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

    def 'a step that maps a value to a copy of itself makes a copy, too: #same'() {
        def rule = Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(A))
        def copy = step('c', rule, [leaf('element')])
        def outer = step('r', unary(), [leaf('x')], new Expr.Body(Optional.of(leaf('element')), copy))

        when:
        def result = types.makesCopy(outer, outer.step.get())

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

    def 'a #kind step for a marked #declared is wrapped: #wrapped'() {
        TypeElement declaration = Mock()
        Name name = Mock()
        def target = T.withModifiability(Modifiability.UNMODIFIABLE)
        def rule = Rule.of(kind, 'r', 1, JOIN, Premise.from(A))
        def value = new Expr(target, 'r', Optional.of(new Expr.Step(rule, [leaf('x')], [])))

        when:
        def result = types.isWrapped(value, value.step.get())

        then:
        asked * ctx.asTypeElement(T.type) >> Optional.of(declaration)
        asked * declaration.qualifiedName >> name
        asked * name.toString() >> declared
        0 * _

        expect:
        result == wrapped

        where:
        kind           | declared           | asked | wrapped
        Rule.Kind.COPY | 'java.util.List'   | 1     | true
        Rule.Kind.WRAP | 'java.util.Set'    | 1     | true
        Rule.Kind.COPY | 'java.lang.Object' | 1     | false
        Rule.Kind.USE  | 'java.util.List'   | 0     | false
    }

    def 'a wrapped copy has the declared type and no cast'() {
        ExpressionTypes subject = Spy(constructorArgs: [ctx])
        def rule = Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(T))
        def value = step('r', rule, [leaf('x')])

        when:
        def actual = subject.actualType(value)

        then:
        1 * subject.typeOf(value) >> T.type
        1 * subject.passedOn(value.step.get(), T.type) >> Optional.of(A.type)
        1 * subject.isWrapped(value, value.step.get()) >> true
        1 * subject._
        0 * _

        expect:
        actual == T.type
    }

    def 'a wrapped copy is no copy that needs a cast'() {
        ExpressionTypes subject = Spy(constructorArgs: [ctx])
        def rule = Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(T))
        def value = step('r', rule, [leaf('x')])

        when:
        def cast = subject.isCopy(value, T.type)

        then:
        1 * subject.makesCopy(value, value.step.get()) >> true
        1 * subject.isWrapped(value, value.step.get()) >> true
        1 * subject._
        0 * _

        expect:
        !cast
    }
}
