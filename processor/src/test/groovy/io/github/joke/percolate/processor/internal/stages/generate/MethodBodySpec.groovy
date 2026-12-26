package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.BodyCodegen
import io.github.joke.percolate.spi.BodyRenderContext
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MemberRequest
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion

import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The statements of one method, made from its values.
 */
@Tag('unit')
class MethodBodySpec extends Specification {

    static final TypeUse A = type('A')
    static final TypeUse T = type('T')

    static final OperationCodegen JOIN = { IncomingValues values ->
        CodeBlock.of('f($L)', values.byGroupPosition(0))
    } as OperationCodegen

    static final OperationCodegen TWO = { IncomingValues values ->
        CodeBlock.of('g($L, $L)', values.byName('left'), values.byName('right'))
    } as OperationCodegen

    MemberPlan members = Mock()
    TypeNameRenderer typeNames = Mock()
    ResolveCtx ctx = Mock()

    static Expr leaf(final String name, final TypeUse use = A) {
        new Expr(use, name, Optional.empty())
    }

    static Expr step(final String name, final Rule rule, final List<Expr> operands, final Expr.Body body = null) {
        new Expr(T, name, Optional.of(new Expr.Step(rule, operands, Optional.ofNullable(body))))
    }

    static Rule unary(final OperationCodegen codegen = JOIN, final TypeUse use = A) {
        Rule.of(Rule.Kind.CONVERT, 'u', 1, codegen, Premise.from(use))
    }

    static Rule binary() {
        Rule.of(Rule.Kind.CONVERT, 'b', 1, TWO, Premise.from('left', A), Premise.from('right', A))
    }

    MethodBody body(final Expr result, final boolean isFinal = false, final boolean isVar = true) {
        new MethodBody(
                new Locals(result, []), members, new LocalStyle(isFinal, isVar), typeNames, ctx,
                SourceVersion.RELEASE_11)
    }

    def 'a chain stays inline in one return statement'() {
        def result = step('r', unary(), [step('i', unary(), [leaf('x')])])

        when:
        def code = body(result).render(result).toString()

        then:
        0 * _

        expect:
        code == 'return f(f(x));\n'
    }

    def 'an argument of a step with two arguments gets a local variable declared with #prefix'() {
        def shared = step('name', unary(), [leaf('x')])
        def result = step('r', binary(), [shared, shared])

        when:
        def code = body(result, isFinal, isVar).render(result).toString()

        then:
        renders * typeNames.render(shared.type.type) >> ClassName.get('p', 'T')
        (2 * casts) * ctx.isSameType(A.type, shared.type.type) >> true
        0 * _

        expect:
        code == "${prefix} name = f(x);\nreturn g(name, name);\n"

        where:
        isFinal | isVar | renders | casts | prefix
        false   | true  | 0       | 1     | 'var'
        true    | true  | 0       | 1     | 'final var'
        false   | false | 1       | 0     | 'p.T'
    }

    def 'a rule that renders statements is the complete body'() {
        BodyCodegen codegen = { BodyRenderContext context -> CodeBlock.of('switch ($L);\n', context.single()) } as BodyCodegen
        def result = step('r', Rule.statements(Rule.Kind.CONVERT, 's', 1, codegen, Premise.from(A)), [leaf('x')])

        when:
        def code = body(result).render(result).toString()

        then:
        0 * _

        expect:
        code == 'switch (x);\n'
        body(result).statements(leaf('x')).empty
    }

    def 'statements below the root become a helper method that the expression calls'() {
        BodyCodegen codegen = { BodyRenderContext context -> CodeBlock.of('s($L);\n', context.single()) } as BodyCodegen
        def rule = Rule.statements(Rule.Kind.CONVERT, 'enum conversion', 1, codegen, Premise.from(A))
        def below = step('i', rule, [leaf('x')])
        def result = step('r', unary(JOIN, T), [below])
        def parameter = new MemberRequest.Parameter(ClassName.get('p', 'A'), 'source')

        when:
        def code = body(result).render(result).toString()

        then:
        1 * typeNames.render(A.type) >> ClassName.get('p', 'A')
        1 * ctx.simpleName(below.type.type) >> 'T'
        1 * typeNames.render(below.type.type) >> ClassName.get('p', 'T')
        1 * members.bodyHelper('toT', ClassName.get('p', 'T'), [parameter], CodeBlock.of('s($L);\n', CodeBlock.of('$N', 'source'))) >> 'toT'
        1 * ctx.isSameType(A.type, A.type) >> true
        0 * _

        expect:
        code == 'return f(toT(x));\n'
    }

    def 'a lambda body with statements or variables is a block'() {
        BodyCodegen codegen = { BodyRenderContext context -> CodeBlock.of('s();\n') } as BodyCodegen
        def statements = step('r', Rule.statements(Rule.Kind.CONVERT, 's', 1, codegen), [])

        when:
        def code = CodeBlock.builder().addStatement('x($L)', body(statements).lambdaBody(statements, leaf('o'), true)).build().toString()

        then:
        0 * _

        expect:
        code.startsWith('x({\n')
        code.contains('s();')
    }

    def 'a lambda body with a local variable is a block with a return'() {
        def shared = step('name', unary(), [leaf('x')])
        def result = step('r', binary(), [shared, shared])

        when:
        def code = CodeBlock.builder().addStatement('x($L)', body(result).lambdaBody(result, leaf('o'), true)).build().toString()

        then:
        2 * ctx.isSameType(A.type, shared.type.type) >> true
        1 * ctx.isSameType(result.type.type, result.type.type) >> true
        0 * _

        expect:
        code.contains('var name = f(x);')
        code.contains('return g(name, name);')
    }

    def 'a plain lambda body is only the result'() {
        def result = step('r', unary(), [leaf('x')])

        when:
        def code = body(result).lambdaBody(result, leaf('o'), true).toString()

        then:
        1 * ctx.isSameType(A.type, result.type.type) >> false
        1 * ctx.isSameType(result.type.type, result.type.type) >> true
        0 * _

        expect:
        code == 'f(x)'
    }

    def 'a lambda that gives its operand back as a copy is not cast, another one is: given back #givesBack'() {
        def copy = step('r', Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(A)), [leaf('x')])
        def operand = leaf('o', T)
        MethodBody body = Spy(constructorArgs: [
                new Locals(copy, []), members, new LocalStyle(false, false), typeNames, ctx,
                SourceVersion.RELEASE_11])

        when:
        def code = body.lambdaBody(copy, operand, givesBack).toString()

        then:
        asked * body.isCopyOf(operand, copy) >> true
        operands * body.operand(copy) >> CodeBlock.of('plain')
        results * body.result(copy) >> CodeBlock.of('cast')
        1 * body.statements(copy) >> Optional.empty()
        1 * body.declarations(copy) >> CodeBlock.builder()
        1 * body.returned({ CodeBlock.Builder declarations -> declarations.empty }, CodeBlock.of(expected)) >> {
            callRealMethod()
        }
        1 * body._
        0 * _

        expect:
        code == expected

        where:
        givesBack | asked | operands | results | expected
        true      | 1     | 1        | 0       | 'plain'
        false     | 0     | 0        | 1       | 'cast'
    }

    def 'the result of a lambda is cast if its own type is a subtype'() {
        def method = FakeElements.method('m', FakeType.declared('Sub'))
        def result = step('r', unary().calling(call(method)), [leaf('x')])

        when:
        def code = body(result).result(result).toString()

        then:
        1 * ctx.isSameType(method.returnType, result.type.type) >> same
        casts * ctx.isDeclared(result.type.type) >> true
        casts * ctx.isPrimitive(method.returnType) >> false
        casts * typeNames.render(result.type.type) >> ClassName.get('p', 'T')
        0 * _

        expect:
        code == expected

        where:
        same  | casts | expected
        false | 1     | '(p.T) f(x)'
        true  | 0     | 'f(x)'
    }

    def 'the content of a wrapper in a lambda is cast to its declared type'() {
        def element = type('Animal')
        def dog = type('Dog')
        def wrap = Rule.of(Rule.Kind.WRAP, 'wrap', 1, JOIN, Premise.from(element))
        def result = step('r', wrap, [leaf('x', dog)])

        when:
        def code = body(result).result(result).toString()

        then:
        1 * ctx.isSameType(dog.type, element.type) >> false
        1 * ctx.isDeclared(element.type) >> true
        1 * ctx.isPrimitive(dog.type) >> false
        1 * typeNames.render(element.type) >> ClassName.get('p', 'Animal')
        1 * ctx.isSameType(element.type, result.type.type) >> false
        1 * ctx.isSameType(result.type.type, result.type.type) >> true
        0 * _

        expect:
        code == 'f((p.Animal) x)'
    }

    def 'a value that is a local variable already has its declared type'() {
        def shared = step('name', unary(), [leaf('x')])
        def result = step('r', binary(), [shared, shared])
        def body = body(result)
        body.declare(CodeBlock.builder(), shared)

        when:
        def code = body.typed(shared, T.type).toString()

        then:
        0 * _

        expect:
        code == 'name'
    }

    def 'an expression of the type #actual is cast to a declared type: #expected'() {
        TypeUse declared = type('T')
        TypeUse from = type(actual)

        when:
        def other = body(leaf('r')).isOtherType(from.type, declared.type)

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
        def single = new Expr.Step(unary(JOIN, T), [operand], Optional.empty())
        def two = new Expr.Step(binary(), [operand, operand], Optional.empty())
        def result = T.type

        when:
        def passed = body(leaf('r')).passedOn(single, result)
        def many = body(leaf('r')).passedOn(two, result)

        then:
        1 * ctx.isSameType(T.type, result) >> true
        0 * _

        expect:
        passed == Optional.of(operand.type.type)
        many.empty
    }

    def 'a lambda is woven around its operand with a variable for the element'() {
        ScopeCodegen weave = { CodeBlock operand, String variable, CodeBlock content ->
            CodeBlock.of('$L.map($L -> $L)', operand, variable, content)
        } as ScopeCodegen
        def variable = leaf('element', type('Person'))
        def rule = Rule.mapping(Rule.Kind.EACH, 
                'm', 1, weave, Premise.from(A), Premise.each(type('Person'), A))
        def inner = new Expr(A, '', Optional.empty())
        def result = step('r', rule, [leaf('list')], new Expr.Body(variable, inner))

        when:
        def code = body(result).render(result, result.step.get()).toString()

        then:
        1 * ctx.isSameType(T.type, A.type) >> false
        1 * ctx.isSameType(A.type, A.type) >> true
        0 * _

        expect:
        code.startsWith('list.map(person -> ')
    }

    def 'a copy of a value is cast where its type is not the declared one: declared type #declared'() {
        def rule = Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(A))
        def copy = step('r', rule, [leaf('x')])

        when:
        def result = body(copy).isCopy(copy, A.type)

        then:
        1 * ctx.isDeclared(A.type) >> declared
        0 * _

        expect:
        result == declared

        where:
        declared << [true, false]
    }

    def 'a step gives its operand back if both have one type: #same'() {
        def operand = leaf('x')
        def result = step('r', unary(), [operand])

        when:
        def givesBack = body(leaf('r')).givesBack(result, result.step.get())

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
        def outer = step('r', unary(), [leaf('x')], new Expr.Body(leaf('element'), copy))

        when:
        def result = body(outer).makesCopy(outer, outer.step.get())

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

    def 'the incoming values of a step have the members that its rule requests'() {
        def request = MemberRequest.field(ClassName.get('p', 'F'), CodeBlock.of('null'), 'key')
        def step = new Expr.Step(unary().withMemberRequests([request]), [leaf('x')], Optional.empty())

        when:
        def incoming = body(leaf('r')).incoming(step)

        then:
        1 * members.reference('key') >> CodeBlock.of('F')
        0 * _

        expect:
        incoming.member('key').toString() == 'F'
        incoming.byName('value').toString() == 'x'
    }
}
