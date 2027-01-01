package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * One body of a step, as a lambda or apart.
 */
@Tag('unit')
class StepBodySpec extends Specification {

    MethodBody method = Mock()

    Expr mapped = new Expr(type('T'), 'result', Optional.empty())
    Expr result = new Expr(type('T'), '', Optional.empty())
    Premise premise = Premise.each(type('A'), type('B'))
    Expr.Step step = new Expr.Step(Rule.of(Rule.Kind.EACH, 'e', 1, Mock(Codegen), [premise]), [], [])

    StepBody body(final Optional<String> name = Optional.of('item')) {
        new StepBody(method, new Locals(result, []), mapped, step, premise, result, name, Optional.empty())
    }

    def 'the lambda has the variable and the content, which is rendered one time'() {
        def body = body()

        when:
        def lambdas = [body.lambda(), body.lambda()]

        then:
        1 * method.lambdaBody(mapped, step, result) >> CodeBlock.of('f(item)')
        0 * _

        expect:
        lambdas*.toString() == ['item -> f(item)'] * 2
        body.variable() == 'item'
    }

    def 'a body gives its variable back if it has the same type and only reads it: #content, same type #same'() {
        def body = body()

        when:
        def identity = body.identity

        then:
        1 * method.isSameType(premise.variable.get(), premise.type) >> same
        (same ? 1 : 0) * method.lambdaBody(mapped, step, result) >> content
        0 * _

        expect:
        identity == expected

        where:
        same  | content                           | expected
        true  | CodeBlock.of('item')              | true
        false | CodeBlock.of('item')              | false
        true  | CodeBlock.of('other')             | false
        true  | CodeBlock.of('item$Z.stream()')   | false
        true  | CodeBlock.of('$L$Z.get()', 'item') | false
    }

    def 'a body without a name of its own is never its variable and has no lambda'() {
        def body = body(Optional.empty())

        when:
        def identity = body.identity

        then:
        0 * _

        expect:
        !identity

        when:
        body.lambda()

        then:
        thrown(IllegalStateException)
        0 * _
    }

    def 'apart, a body is the variables that it needs and its value, rendered one time'() {
        def body = body()
        def declared = CodeBlock.builder().addStatement('var x = 1')

        when:
        def answers = [body.declarations(), body.value(), body.declarations()]

        then:
        1 * method.declarations(result) >> declared
        1 * method.inline(result) >> CodeBlock.of('x')
        0 * _

        expect:
        answers*.toString() == ['var x = 1;\n', 'x', 'var x = 1;\n']
    }

    def 'a second rendering of a body starts with the names of the first one'() {
        def locals = new Locals(result, [])
        def body = new StepBody(method, locals, mapped, step, premise, result, Optional.of('item'), Optional.empty())

        when:
        def lambda = body.lambda()
        def value = body.value()

        then:
        1 * method.lambdaBody(mapped, step, result) >> { CodeBlock.of('$N', locals.newName('n')) }
        1 * method.declarations(result) >> CodeBlock.builder()
        1 * method.inline(result) >> { CodeBlock.of('$N', locals.newName('n')) }
        0 * _

        expect:
        lambda.toString() == 'item -> n'
        value.toString() == 'n'
        locals.newName('n') == 'n_'
    }

    def 'the lambda of statements that were rendered apart calls their helper method'() {
        def sifted = new Expr(type('T'), '', Optional.of(step))
        def body = new StepBody(method, new Locals(sifted, []), mapped, step, premise, sifted, Optional.of('item'), Optional.empty())
        def declared = CodeBlock.builder()

        when:
        body.value()
        def lambda = body.lambda()

        then:
        1 * method.declarations(sifted) >> declared
        1 * method.inline(sifted) >> CodeBlock.of('helper(item)')
        1 * method.isStatements(step) >> true
        1 * method.returned({ it.build().empty }, CodeBlock.of('helper(item)')) >> CodeBlock.of('helper(item)')
        0 * _

        expect:
        lambda.toString() == 'item -> helper(item)'
    }

    def 'an expression that was rendered apart is rendered again as a lambda'() {
        def inner = new Expr(type('T'), '', Optional.of(step))
        def body = new StepBody(method, new Locals(inner, []), mapped, step, premise, inner, Optional.of('item'), Optional.empty())

        when:
        body.value()
        def lambda = body.lambda()

        then:
        1 * method.declarations(inner) >> CodeBlock.builder()
        1 * method.inline(inner) >> CodeBlock.of('f(item)')
        1 * method.isStatements(step) >> false
        1 * method.lambdaBody(mapped, step, inner) >> CodeBlock.of('g(item)')
        0 * _

        expect:
        lambda.toString() == 'item -> g(item)'
    }

    def 'statements that were not rendered apart are the body of the lambda'() {
        def sifted = new Expr(type('T'), '', Optional.of(step))
        def body = new StepBody(method, new Locals(sifted, []), mapped, step, premise, sifted, Optional.of('item'), Optional.empty())

        when:
        def lambda = body.lambda()

        then:
        1 * method.lambdaBody(mapped, step, sifted) >> CodeBlock.of('{}')
        0 * _

        expect:
        lambda.toString() == 'item -> {}'
    }
}
