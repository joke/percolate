package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.BranchBody
import io.github.joke.percolate.spi.BranchCodegen
import io.github.joke.percolate.spi.BranchRenderContext
import io.github.joke.percolate.spi.MemberRequest
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.SourceVersion

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The statements of a step with branches: its bodies, the declaration of each branch variable and the helper method.
 */
@Tag('unit')
class BranchStatementsSpec extends Specification {

    static final TypeUse S = type('S')
    static final TypeUse T = type('T')
    static final TypeUse SUB = type('Sub')

    MethodBody body = Mock()
    MemberPlan members = Mock()
    TypeNameRenderer typeNames = Mock()
    ResolveCtx ctx = Mock()

    Expr source = new Expr(S, 'pet', Optional.empty())
    Expr variable = new Expr(SUB, 'element', Optional.empty())
    Expr branched = new Expr(T, '', Optional.empty())
    Expr other = new Expr(T, 'spare', Optional.empty())

    Locals locals = new Locals(source, [])

    @Subject
    BranchStatements statements = statementsWith(false, false)

    BranchStatements statementsWith(final boolean isFinal, final boolean isVar) {
        new BranchStatements(
                body, locals, members, new LocalStyle(isFinal, isVar), typeNames, ctx, SourceVersion.RELEASE_11)
    }

    Expr branching(final BranchCodegen codegen) {
        def rule = Rule.branching(
                'b', 1, codegen, [Premise.source(S), Premise.branch(SUB, T), Premise.otherwise(T, 'why')])
        def bodies = [new Expr.Body(Optional.of(variable), branched), new Expr.Body(Optional.empty(), other)]
        new Expr(T, 'result', Optional.of(new Expr.Step(rule, [source], bodies)))
    }

    def 'the codegen gets the source, each branch with its variable and cast, and the body for the other values'() {
        BranchRenderContext context = null
        def value = branching { BranchRenderContext given ->
            context = given
            CodeBlock.of('code')
        }

        when:
        def code = statements.statements(value.step.get())

        then:
        1 * body.operand(source) >> CodeBlock.of('pet')
        2 * body.typeOf(variable) >> SUB.type
        1 * typeNames.render(SUB.type) >> ClassName.get('p', 'Sub')
        1 * body.declarations(branched) >> CodeBlock.builder()
        1 * body.inline(branched) >> CodeBlock.of('mapped()')
        1 * body.declarations(other) >> CodeBlock.builder()
        1 * body.inline(other) >> CodeBlock.of('spare()')
        0 * _

        expect:
        code.toString() == 'code'
        context.source().toString() == 'pet'
        context.sourceVersion() == SourceVersion.RELEASE_11
        context.branches()*.variable == ['sub']
        context.branches()[0].type.is(SUB.type)
        context.branches()[0].cast.toString() == 'p.Sub sub = (p.Sub) pet;\n'
        context.branches()[0].body == new BranchBody(CodeBlock.builder().build(), CodeBlock.of('mapped()'))
        context.otherwise().get().value.toString() == 'spare()'
    }

    def 'the declaration of a branch variable follows the style: final #isFinal, var #isVar'() {
        def subject = statementsWith(isFinal, isVar)

        when:
        def code = subject.castDeclaration('sub', SUB.type, CodeBlock.of('pet')).toString()

        then:
        1 * typeNames.render(SUB.type) >> ClassName.get('p', 'Sub')
        0 * _

        expect:
        code == expected

        where:
        isFinal | isVar | expected
        false   | false | 'p.Sub sub = (p.Sub) pet;\n'
        true    | false | 'final p.Sub sub = (p.Sub) pet;\n'
        false   | true  | 'var sub = (p.Sub) pet;\n'
        true    | true  | 'final var sub = (p.Sub) pet;\n'
    }

    def 'the values that the bodies read and do not declare are parameters of the helper'() {
        def inner = new Expr(SUB, 'element', Optional.empty())
        def nested = new Expr.Body(Optional.of(inner), inner)
        def lambda = Rule.mapping(
                Rule.Kind.EACH, 'e', 1, null, Premise.from(SUB), Premise.each(SUB, T))
        def parameter = new Expr(S, 'tag', Optional.empty())
        def mapped = new Expr(T, '', Optional.of(new Expr.Step(lambda, [parameter], [nested])))
        def rule = Rule.branching('b', 1, Mock(BranchCodegen), [Premise.source(S), Premise.branch(SUB, T)])
        def value = new Expr(T, 'result', Optional.of(
                new Expr.Step(rule, [source], [new Expr.Body(Optional.of(variable), mapped)])))

        expect:
        statements.outside(value) == [parameter]
    }

    def 'a selection that is a part of an expression is the body of a method of the class, which gets what it reads'() {
        BranchStatements subject = Spy(constructorArgs: [
                body, locals, members, new LocalStyle(false, false), typeNames, ctx, SourceVersion.RELEASE_11])
        def parameter = new Expr(S, 'tag', Optional.empty())
        def value = branching(Mock(BranchCodegen))

        when:
        def code = CodeBlock.of('$L\n', subject.call(value, value.step.get())).toString()

        then:
        1 * subject.outside(value) >> [parameter, source]
        1 * subject.statements(value.step.get()) >> CodeBlock.of('code')
        2 * body.typeOf(value) >> T.type
        1 * body.typeOf(source) >> S.type
        1 * body.typeOf(parameter) >> SUB.type
        1 * typeNames.render(T.type) >> ClassName.get('p', 'T')
        1 * typeNames.render(S.type) >> ClassName.get('p', 'S')
        1 * typeNames.render(SUB.type) >> ClassName.get('p', 'Sub')
        1 * ctx.simpleName(T.type) >> 'T'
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
}
