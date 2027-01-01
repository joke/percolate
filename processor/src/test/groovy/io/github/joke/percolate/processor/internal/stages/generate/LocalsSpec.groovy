package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Rule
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
                        rule(name, 1, operands.indices.collect { Premise.from("p$it", type('A')) } as Premise[]),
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
        def rule = Rule.of(Rule.Kind.BRANCH, 'b', 1, Mock(Codegen), [Premise.source(type('A'))])
        def locals = new Locals(new Expr(type('A'), 'result', Optional.of(new Expr.Step(rule, [source], []))), [])

        expect:
        locals.isLocal(source)
    }

    def 'the variable of a body can be read with a reference that the strategy gives'() {
        def locals = new Locals(value('r', []), [])
        def variable = value('element')

        when:
        locals.bind(variable, CodeBlock.of('entry.getKey()'))

        then:
        0 * _

        expect:
        locals.isDeclared(variable)
        !locals.isLocal(variable)
        locals.reference(variable).toString() == 'entry.getKey()'
    }

    def 'a new name is not one that is already in use'() {
        def locals = new Locals(value('r', []), ['entry'])

        when:
        def names = [locals.newName('entry'), locals.newName('entry'), locals.newName('map')]

        then:
        0 * _

        expect:
        names == ['entry_', 'entry__', 'map']
    }

    def 'the source of statements with bodies gets a variable, like that of a branch'() {
        def source = value('pet', [])
        def premises = [Premise.source(type('A')), Premise.each(type('A'), type('A'))]
        def rule = Rule.of(Rule.Kind.CONVERT, 's', 1, Codegen.statements { null }, premises)
        def body = new Expr.Body(Optional.of(value('element')), value('inner'))
        def locals = new Locals(new Expr(type('A'), 'result', Optional.of(new Expr.Step(rule, [source], [body]))), [])

        expect:
        locals.isLocal(source)
    }

    def 'what an isolated rendering declares is declared for it only'() {
        def locals = new Locals(value('r', []), [])
        def variable = value('element')

        when:
        def inside = locals.isolated { locals.declare(variable); locals.isDeclared(variable) }

        then:
        0 * _

        expect:
        inside
        !locals.isDeclared(variable)
    }

    def 'a rendering with the names of before gives them again, and the names that are taken stay taken'() {
        def locals = new Locals(new Expr(type('T'), '', Optional.empty()), [])
        def start = locals.snapshot()
        def first = locals.newName('n')

        expect:
        locals.replayed(start) { locals.newName('n') } == first
        locals.newName('n') == 'n_'
    }
}
