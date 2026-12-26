package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.BranchCodegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Which values of a method body get a local variable, and its name.
 */
@Tag('unit')
class LocalsSpec extends Specification {

    Expr value(final String name, final List<Expr> operands = null, final Expr.Body body = null) {
        def step = operands == null ? Optional.empty()
                : Optional.of(new Expr.Step(
                        rule(name, 1, operands.collect { Premise.from(type('A')) } as Premise[]),
                        operands,
                        body == null ? [] : [body]))
        new Expr(type('A'), name, step)
    }

    def 'an argument of a step with more arguments than one gets a variable, and a single argument does not'() {
        def shared = value('shared', [])
        def single = value('single', [])
        def chain = value('chain', [single])
        def locals = new Locals(value('result', [shared, chain]), [])

        expect:
        locals.isLocal(shared)
        locals.isLocal(chain)
        !locals.isLocal(single)
        !locals.isLocal(value('parameter'))
    }

    def 'a value from a text stays where it is used, also next to other arguments'() {
        def fallback = value('fallback', [])
        def operand = value('operand', [])
        def premises = [Premise.text('fallback', type('S'), type('A'), 'x'), Premise.from(type('A'))] as Premise[]
        def step = new Expr.Step(rule('coalesce', 1, premises), [fallback, operand], [])
        def locals = new Locals(new Expr(type('A'), 'result', Optional.of(step)), [])

        expect:
        !locals.isLocal(fallback)
        locals.isLocal(operand)
    }

    def 'a value that two steps use gets a variable, also from a lambda'() {
        def shared = value('shared', [])
        def body = new Expr.Body(Optional.of(value('element')), value('inner', [shared]))
        def locals = new Locals(value('result', [value('other', [shared])], body), [])

        expect:
        locals.isLocal(shared)
    }

    def 'a variable is named after the value and does not hide a parameter'() {
        def person = value('person', [])
        def anonymous = value('', [])
        def locals = new Locals(person, ['person'])

        expect:
        !locals.isDeclared(person)

        when:
        def names = [locals.declare(person), locals.declare(anonymous)]

        then:
        0 * _

        expect:
        names == ['person_', 'value']
        locals.isDeclared(person)
        locals.reference(person).toString() == 'person_'
        locals.reference(value('other')).toString() == 'other'
    }

    def 'the variable of a lambda is named after its type'() {
        def locals = new Locals(value('r', []), [])
        def variable = new Expr(type('Person'), 'element', Optional.empty())

        when:
        def name = locals.declareElement(variable)

        then:
        0 * _

        expect:
        name == 'person'
        locals.reference(variable).toString() == 'person'
        locals.lambdaName(FakeType.marker(javax.lang.model.type.TypeKind.INT)) == 'element'
    }

    def 'the source of a step with branches gets a variable, although the step has one argument'() {
        def source = value('pet', [])
        def rule = Rule.branching('b', 1, Mock(BranchCodegen), [Premise.source(type('A'))])
        def locals = new Locals(new Expr(type('A'), 'result', Optional.of(new Expr.Step(rule, [source], []))), [])

        expect:
        locals.isLocal(source)
    }
}
