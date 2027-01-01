package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.code.MemberRequest
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag


import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The calls of the helper methods, and what their parameters are.
 */
@Tag('unit')
class HelperCallsSpec extends Specification {

    static final TypeUse A = type('A')
    static final TypeUse T = type('T')

    static final Codegen JOIN = { CodeContext code -> CodeBlock.of('f($L)', code.value()) } as Codegen

    MemberPlan members = Mock()
    TypeNameRenderer typeNames = Mock()
    ResolveCtx ctx = Mock()

    static Expr leaf(final String name, final TypeUse use = A) {
        new Expr(use, name, Optional.empty())
    }

    static Expr step(final String name, final Rule rule, final List<Expr> operands, final Expr.Body body = null) {
        new Expr(T, name, Optional.of(new Expr.Step(rule, operands, body == null ? [] : [body])))
    }

    static Rule unary() {
        Rule.of(Rule.Kind.CONVERT, 'u', 1, JOIN, Premise.from(A))
    }

    def 'the values that the bodies read and do not declare are parameters of the helper'() {
        def variable = leaf('element', type('Sub'))
        def inner = leaf('element', type('Sub'))
        def nested = new Expr.Body(Optional.of(inner), inner)
        def lambda = Rule.of(Rule.Kind.EACH, 'e', 1, JOIN, Premise.from(A), Premise.each(A, T))
        def parameter = leaf('tag')
        def mapped = step('', lambda, [parameter], nested)
        def value = step('result', unary(), [leaf('pet')], new Expr.Body(Optional.of(variable), mapped))

        expect:
        new HelperCalls(Mock(MethodBody), Mock(Locals), members, typeNames, ctx).outside(value) == [parameter]
    }

    def 'a selection that is a part of an expression is the body of a method of the class, which gets what it reads'() {
        def source = leaf('pet', type('S'))
        def parameter = leaf('tag', type('Sub'))
        def value = step('result', unary(), [source], new Expr.Body(Optional.empty(), leaf('other')))
        MethodBody method = Mock()
        HelperCalls subject = Spy(constructorArgs: [method, new Locals(value, []), members, typeNames, ctx])

        when:
        def code = CodeBlock.of('$L\n', subject.instanceCall(value, value.step.get())).toString()

        then:
        1 * subject.outside(value) >> [parameter, source]
        1 * method.rendered(value, value.step.get()) >> CodeBlock.of('code')
        2 * method.typeOf(value) >> T
        1 * method.typeOf(source) >> source.type
        1 * method.typeOf(parameter) >> parameter.type
        1 * typeNames.render(T.type) >> ClassName.get('p', 'T')
        1 * typeNames.render(source.type.type) >> ClassName.get('p', 'S')
        1 * typeNames.render(parameter.type.type) >> ClassName.get('p', 'Sub')
        1 * ctx.simpleName(T) >> 'T'
        1 * members.instanceHelper(
                'toT',
                ClassName.get('p', 'T'),
                { List<MemberRequest.Parameter> parameters -> parameters*.name == ['pet', 'tag'] },
                CodeBlock.of('code')) >> 'toT'
        1 * subject._
        0 * _

        expect:
        code == 'toT(pet, tag)\n'
    }

    def 'statements without bodies are a shared helper, whose parameters have names of their own'() {
        def statements = Codegen.statements { CodeContext code -> CodeBlock.of('return $L;\n', code.value()) }
        def operand = leaf('text')
        def value = step('result', Rule.of(Rule.Kind.CONVERT, 's', 1, statements, Premise.from(A)), [operand])
        MethodBody method = Mock()
        MethodBody helper = Mock()
        def names = new HelperCalls(method, new Locals(value, []), members, typeNames, ctx)

        when:
        def call = CodeBlock.of('$L\n', names.helperCall(value, value.step.get())).toString()

        then:
        2 * method.declaredType(value.step.get(), 0) >> A
        1 * typeNames.render(A.type) >> ClassName.get('p', 'A')
        1 * method.helper(value, ['source']) >> helper
        1 * helper.code(value, value.step.get()) { it.apply(0).toString() == 'source' } >> { List arguments ->
            new StepCode(helper, new Locals(value, []), arguments[0], arguments[1], arguments[2])
        }
        2 * method.typeOf(value) >> T
        1 * ctx.simpleName(T) >> 'T'
        1 * typeNames.render(T.type) >> ClassName.get('p', 'T')
        1 * members.bodyHelper(
                'toT',
                ClassName.get('p', 'T'),
                [new MemberRequest.Parameter(ClassName.get('p', 'A'), 'source')],
                CodeBlock.of('return $L;\n', CodeBlock.of('$N', 'source'))) >> 'toT'
        1 * method.typed(operand, A) >> CodeBlock.of('text')
        0 * _

        expect:
        call == 'toT(text)\n'
    }
}
