package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.Premise
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The values of the generated code, and the name of a method in an error.
 */
@Tag('unit')
class ExprAndMethodPlanSpec extends Specification {

    def 'the steps of a value are its own and each step below it, also in a lambda'() {
        def first = new Expr.Step(rule('first'), [], Optional.empty())
        def second = new Expr.Step(rule('second'), [], Optional.empty())
        def operand = new Expr(type('A'), 'a', Optional.of(first))
        def body = new Expr.Body(
                new Expr(type('B'), 'b', Optional.empty()), new Expr(type('C'), 'c', Optional.of(second)))
        def top = new Expr.Step(rule('top', 1, Premise.from(type('A'))), [operand], Optional.of(body))

        expect:
        new Expr(type('D'), 'd', Optional.of(top)).steps().collect() == [top, first, second]
        new Expr(type('D'), 'd', Optional.empty()).steps().collect() == []
    }

    def 'the values of a value are itself, its operands and the values of a lambda'() {
        def operand = new Expr(type('A'), 'a', Optional.empty())
        def variable = new Expr(type('B'), 'b', Optional.empty())
        def result = new Expr(type('C'), 'c', Optional.empty())
        def top = new Expr.Step(
                rule('top', 1, Premise.from(type('A'))), [operand], Optional.of(new Expr.Body(variable, result)))
        def value = new Expr(type('D'), 'd', Optional.of(top))

        expect:
        value.values().collect() == [value, operand, variable, result]
    }

    def 'a value is only equal to itself'() {
        def value = new Expr(type('A'), 'a', Optional.empty())

        expect:
        value != new Expr(type('A'), 'a', Optional.empty())
    }

    def 'the signature of a method names its parameter types'() {
        expect:
        plan(method('map', null, param('a', type('A').type), param('b', type('B').type)), node()).signature()
                == 'map(A,B)'
    }
}
