package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Rule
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
        1 * method.isSameType(premise.variable.get().type, premise.type.type) >> same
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
}
