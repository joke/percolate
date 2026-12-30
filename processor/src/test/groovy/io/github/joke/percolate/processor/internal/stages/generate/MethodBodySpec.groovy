package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.CodeContext
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.MemberRequest
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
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

    static final Codegen JOIN = { CodeContext code -> CodeBlock.of('f($L)', code.value()) } as Codegen

    static final Codegen TWO = { CodeContext code ->
        CodeBlock.of('g($L, $L)', code.value('left'), code.value('right'))
    } as Codegen

    MemberPlan members = Mock()
    TypeNameRenderer typeNames = Mock()
    ResolveCtx ctx = Mock()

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
        def codegen = Codegen.statements { CodeContext context -> CodeBlock.of('switch ($L);\n', context.value()) }
        def result = step('r', Rule.of(Rule.Kind.CONVERT, 's', 1, codegen, Premise.from(A)), [leaf('x')])

        when:
        def code = body(result).render(result).toString()

        then:
        0 * _

        expect:
        code == 'switch (x);\n'
        body(result).statements(leaf('x')).empty
    }

    def 'statements at the start of a method stand after the variables that their values need'() {
        def codegen = Codegen.statements { CodeContext context ->
            CodeBlock.of('s($L, $L);\n', context.value('left'), context.value('right'))
        }
        def shared = step('name', unary(), [leaf('x')])
        def rule = Rule.of(Rule.Kind.CONVERT, 's', 1, codegen, Premise.from('left', A), Premise.from('right', A))
        def result = step('r', rule, [shared, shared])

        when:
        def code = body(result).render(result).toString()

        then:
        2 * ctx.isSameType(A.type, shared.type.type) >> true
        0 * _

        expect:
        code == 'var name = f(x);\ns(name, name);\n'
    }

    def 'statements below the root become a helper method that the expression calls'() {
        def codegen = Codegen.statements { CodeContext context -> CodeBlock.of('s($L);\n', context.value()) }
        def rule = Rule.of(Rule.Kind.CONVERT, 'enum conversion', 1, codegen, Premise.from(A))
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
        def codegen = Codegen.statements { CodeContext context -> CodeBlock.of('s();\n') }
        def statements = step('r', Rule.of(Rule.Kind.CONVERT, 's', 1, codegen), [])

        when:
        def code = CodeBlock.builder().addStatement('x($L)', body(statements).lambdaBody(statements, statements.step.get(), statements)).build().toString()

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
        def code = CodeBlock.builder().addStatement('x($L)', body(result).lambdaBody(result, result.step.get(), result)).build().toString()

        then:
        2 * ctx.isSameType(A.type, shared.type.type) >> true
        2 * ctx.isSameType(result.type.type, result.type.type) >> true
        0 * _

        expect:
        code.contains('var name = f(x);')
        code.contains('return g(name, name);')
    }

    def 'a plain lambda body is only the result'() {
        def result = step('r', unary(), [leaf('x')])

        when:
        def code = body(result).lambdaBody(result, result.step.get(), result).toString()

        then:
        1 * ctx.isSameType(result.type.type, A.type) >> false
        1 * ctx.isSameType(A.type, result.type.type) >> false
        1 * ctx.isSameType(result.type.type, result.type.type) >> true
        0 * _

        expect:
        code == 'f(x)'
    }

    def 'a lambda that gives its operand back as a copy is not cast, another one is: given back #givesBack'() {
        def copy = step('r', Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(A)), [leaf('x')])
        MethodBody body = Spy(constructorArgs: [
                new Locals(copy, []), members, new LocalStyle(false, false), typeNames, ctx,
                SourceVersion.RELEASE_11])

        when:
        def code = body.lambdaBody(copy, copy.step.get(), copy).toString()

        then:
        1 * body.statements(copy) >> Optional.empty()
        1 * body.declarations(copy) >> CodeBlock.builder()
        1 * body.isCopyGivenBack(copy, copy.step.get(), copy) >> givesBack
        operands * body.operand(copy) >> CodeBlock.of('plain')
        results * body.result(copy) >> CodeBlock.of('cast')
        1 * body.returned({ CodeBlock.Builder declarations -> declarations.empty }, CodeBlock.of(expected)) >> {
            callRealMethod()
        }
        1 * body._
        0 * _

        expect:
        code == expected

        where:
        givesBack | operands | results | expected
        true      | 1        | 0       | 'plain'
        false     | 0        | 1       | 'cast'
    }

    def 'a copy is given back if the step keeps the type of its source and the result is an inferred copy: #name'() {
        ExpressionTypes types = Mock()
        def copy = step('r', Rule.of(Rule.Kind.COPY, 'copy', 1, JOIN, Premise.from(A)), [leaf('x')])
        def result = leaf('o', T)
        MethodBody body = Spy(constructorArgs: [
                new Locals(copy, []), members, new LocalStyle(false, false), typeNames, ctx,
                SourceVersion.RELEASE_11])

        when:
        def givenBack = body.isCopyGivenBack(copy, copy.step.get(), result)

        then:
        (keeps ? 2 : 1) * body.types() >> types
        1 * types.givesBack(copy, copy.step.get()) >> keeps
        (keeps ? 1 : 0) * types.isInferredCopy(copy.step.get().operands[0], result) >> inferred
        1 * body._
        0 * _

        expect:
        givenBack == expected

        where:
        name            | keeps | inferred | expected
        'another type'  | false | false    | false
        'no copy'       | true  | false    | false
        'a copy'        | true  | true     | true
    }

    def 'a step without a source gives no copy back'() {
        def made = step('r', Rule.of(Rule.Kind.CONVERT, 'c', 1, JOIN), [])

        when:
        def givenBack = body(made).isCopyGivenBack(made, made.step.get(), made)

        then:
        0 * _

        expect:
        !givenBack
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

    def 'a lambda is woven around its operand with a variable for the element'() {
        def weave = { CodeContext code ->
            CodeBlock.of('$L.map($L)', code.value(), code.body().lambda())
        } as Codegen
        def variable = leaf('element', type('Person'))
        def rule = Rule.of(Rule.Kind.EACH, 'm', 1, weave, Premise.from(A), Premise.each(type('Person'), A))
        def inner = new Expr(A, '', Optional.empty())
        def result = step('r', rule, [leaf('list')], new Expr.Body(Optional.of(variable), inner))

        when:
        def code = body(result).rendered(result, result.step.get()).toString()

        then:
        1 * ctx.isSameType(T.type, A.type) >> false
        1 * ctx.isSameType(A.type, A.type) >> true
        0 * _

        expect:
        code.startsWith('list.map(person -> ')
    }

    def 'statements inside of an expression are a helper method, of the class if they have bodies: #name'() {
        def rule = Rule.of(Rule.Kind.BRANCH, 'b', 1, Codegen.statements { CodeBlock.of('') }, Premise.source(A))
        def result = step('r', rule, [leaf('pet')], bodies)
        HelperCalls calls = Mock()
        MethodBody body = Spy(constructorArgs: [
                new Locals(result, []), members, new LocalStyle(false, false), typeNames, ctx,
                SourceVersion.RELEASE_11])

        when:
        def code = body.expression(result, result.step.get()).toString()

        then:
        1 * body.isStatements(result.step.get()) >> true
        1 * body.calls() >> calls
        helpers * calls.helperCall(result, result.step.get()) >> CodeBlock.of('helper()')
        instances * calls.instanceCall(result, result.step.get()) >> CodeBlock.of('helper()')
        1 * body._
        0 * _

        expect:
        code == 'helper()'

        where:
        name             | bodies                                              | helpers | instances
        'without bodies' | null                                                | 1       | 0
        'with a body'    | new Expr.Body(Optional.empty(), leaf('other'))      | 0       | 1
    }

    def 'a local variable that the code asks for follows the style: final #isFinal, var #isVar'() {
        def result = leaf('pet')

        when:
        def code = body(result, isFinal, isVar).local(A.type, 'sub', CodeBlock.of('(p.Sub) pet')).toString()

        then:
        renders * typeNames.render(A.type) >> ClassName.get('p', 'Sub')
        0 * _

        expect:
        code == expected

        where:
        isFinal | isVar | renders | expected
        false   | false | 1       | 'p.Sub sub = (p.Sub) pet;\n'
        true    | false | 1       | 'final p.Sub sub = (p.Sub) pet;\n'
        false   | true  | 0       | 'var sub = (p.Sub) pet;\n'
        true    | true  | 0       | 'final var sub = (p.Sub) pet;\n'
    }

    def 'the members, the source version and the sameness of types come from the collaborators'() {
        def body = body(leaf('r'))

        when:
        def answers = [body.member('key'), body.sourceVersion(), body.isSameType(A.type, T.type)]

        then:
        1 * members.reference('key') >> CodeBlock.of('F')
        1 * ctx.isSameType(A.type, T.type) >> true
        0 * _

        expect:
        answers == [CodeBlock.of('F'), SourceVersion.RELEASE_11, true]
    }
}
