package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.processor.test.Graphs
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The values of one method, put into its cheapest derivation.
 */
@Tag('unit')
class PlanBuilderSpec extends Specification {

    @Subject
    PlanBuilder builder = new PlanBuilder()

    Expr person = new Expr(type('Person'), 'person', Optional.empty())

    static void settle(final GoalNode goal, final Premise[] premises = [], final List<GoalNode> needed = []) {
        goal.settle(land(goal, rule('r', 1, premises), needed))
    }

    PlanBuilder.Scope scope(final Expr source = person, final String name = '', final Map values = [person: person]) {
        new PlanBuilder.Scope(source, name, values, new IdentityHashMap<>())
    }

    def 'the only mapped parameter is the source of the root'() {
        def root = node(source: type('Person'))
        settle(root, [Premise.from(type('Person'))] as Premise[])
        def parameters = inputs(input('person', type('Person')))

        when:
        def value = builder.build(plan(method('map', null), root, [inputs: parameters]))

        then:
        0 * _

        expect:
        value.step.get().operands*.name == ['person']
        value.name == ''
    }

    def 'a declared source wins over the only parameter'() {
        def root = node(source: type('Other'))
        settle(root, [Premise.source(type('Other'))] as Premise[])
        def parameters = inputs(input('person', type('Person')), input('other', type('Other'), true))

        expect:
        builder.build(plan(method('map', null), root, [inputs: parameters, binding: binding(path: ['other'])]))
                .step.get().operands*.name == ['other']
    }

    def 'a named premise takes the ambient input of that name'() {
        def locale = input('locale', type('Locale'), true)
        def root = node(inputs: inputs(locale))
        def premise = Premise.named('language', type('Locale'), 'locale')
        def value = new Expr(type('Locale'), 'locale', Optional.empty())

        expect:
        builder.given(root, premise, scope(null, '', [locale: value])).is(value)
        builder.given(root, Premise.source(type('Person')), scope()).is(person)
    }

    def 'an operand with a goal is built, and a member gets its own scope'() {
        def needed = node(number: 1)
        settle(needed)
        def root = node(binding: binding(members: [name: binding()]))

        when:
        def plain = builder.operand(root, new Operand(Premise.from(type('A')), Optional.of(needed)), scope())
        def member = builder.operand(root, new Operand(Premise.member('name', type('A')), Optional.of(needed)), scope())
        def given = builder.operand(root, new Operand(Premise.source(type('Person')), Optional.empty()), scope())

        then:
        0 * _

        expect:
        plain.name == ''
        member.name == 'name'
        given.is(person)
    }

    def 'the text of the author is a value of the text type, and the rest is built from it'() {
        def needed = node(number: 1)
        settle(needed, [Premise.source(type('String'))] as Premise[])
        def premise = Premise.text('value', type('String'), type('Money'), '7')

        when:
        def value = builder.operand(node(), new Operand(premise, Optional.of(needed)), scope())

        then:
        0 * _

        expect:
        verifyAll(value.step.get().operands[0]) {
            type == type('String')
            name == 'text'
            step.get().operands == []
            step.get().rule.codegen.render(null).toString() == '"7"'
        }
    }

    def 'a member has its declared source, and the argument of a default keeps the name'() {
        def other = new Expr(type('Other'), 'other', Optional.empty())
        def root = node(binding: binding(members: [name: binding(path: ['other']), (Goal.ARGUMENT): binding()]))
        def outer = scope(person, 'target', [other: other])

        expect:
        verifyAll(builder.member(root, 'name', outer)) {
            source.is(other)
            name == 'name'
        }
        verifyAll(builder.member(root, Goal.ARGUMENT, outer)) {
            source == null
            name == 'target'
        }
    }

    def 'a lambda gets its variable as source, and no name'() {
        def needed = node(number: 1)
        settle(needed, [Premise.source(type('A'))] as Premise[])
        def operand = new Operand(Premise.each(type('A'), type('B')), Optional.of(needed))

        when:
        def body = builder.body(node(), operand, scope(person, 'list'))

        then:
        0 * _

        expect:
        body.variable.get().type == type('A')
        body.result.name == ''
        body.result.step.get().operands[0].is(body.variable.get())
    }

    def 'the content of a source that can be absent keeps the name and replaces the parameter'() {
        def needed = node(number: 1)
        settle(needed, [Premise.named('p', type('A'), 'person')] as Premise[])
        def outer = node(inputs: inputs(input('person', type('Person'))))
        def reading = node(number: 2, inputs: inputs(input('person', type('A'), true)))
        reading.settle(land(reading, rule('r', 1, Premise.named('p', type('A'), 'person'))))
        def operand = new Operand(Premise.present(type('A'), type('B')), Optional.of(reading))

        when:
        def body = builder.body(outer, operand, scope(person, 'target'))

        then:
        0 * _

        expect:
        body.result.name == 'target'
        body.result.step.get().operands[0].is(body.variable.get())
    }

    def 'a step has its plain operands and at most one lambda'() {
        def needed = node(number: 1)
        settle(needed)
        def root = node()
        def subject = land(
                root, rule('map', 1, Premise.source(type('Person')), Premise.each(type('A'), type('B'))), [null, needed])

        when:
        def value = builder.step(root, subject, scope(person, 'target'), root.goal.target())

        then:
        0 * _

        expect:
        verifyAll(value) {
            name == 'target'
            step.get().operands == [person]
            step.get().bodies.size() == 1
        }
    }

    def 'one read of one member of one value is one value'() {
        def reading = node(path: ['name'])
        def access = new Access(rule('read', 0, Premise.source(type('Person'))), Optional.empty(), type('A'))
        def accessor = new RuleNode(
                reading, Graphs.FirstStrategy, rule('getter', 1, Premise.source(type('Person'))), [], Subjects.none(),
                [access])
        def shared = scope()

        when:
        def first = builder.read(accessor, 'name', shared)
        def second = builder.read(accessor, 'name', shared)

        then:
        0 * _

        expect:
        first.is(second)
        first.name == 'name'
        first.type == type('A')
        first.step.get().operands == [person]
    }

    def 'each step of a read takes the value of the step before it, a guarded one in the body of its guard'() {
        def unwrap = new Access(rule('value', 0, Premise.source(type('Optional'))), Optional.empty(), type('A'))
        def guard = rule('present', 1, Premise.source(type('A')), Premise.present(type('Inner'), type('B')))
        def guarded = new Access(rule('read', 0, Premise.source(type('Inner'))), Optional.of(guard), type('B'))

        when:
        def value = builder.accessed([unwrap, guarded], 'name', person)

        then:
        0 * _

        expect:
        verifyAll(value) {
            name == 'name'
            type == type('B')
            step.get().rule == guard
            step.get().operands[0].step.get().rule == unwrap.read
            step.get().operands[0].step.get().operands == [person]
            step.get().bodies[0].variable.get().type == type('Inner')
            step.get().bodies[0].result.step.get().rule == guarded.read
            step.get().bodies[0].result.step.get().operands[0].is(step.get().bodies[0].variable.get())
        }
    }

    def 'a source path is read segment by segment before the rest is built'() {
        def rest = node(number: 1)
        settle(rest, [Premise.source(type('A'))] as Premise[])
        def reading = node(path: ['name'])
        def access = new Access(rule('read', 0, Premise.source(type('Person'))), Optional.empty(), type('A'))
        def accessor = new RuleNode(
                reading, Graphs.FirstStrategy, rule('getter', 1, Premise.source(type('Person')), Premise.from(type('A'))),
                [new Operand(Premise.source(type('Person')), Optional.empty()),
                 new Operand(Premise.from(type('A')), Optional.of(rest))],
                Subjects.none(), [access])
        reading.settle(accessor)

        when:
        def value = builder.build(reading, scope())

        then:
        0 * _

        expect:
        value.step.get().operands[0].name == 'name'
    }

    def 'the scope fails for a parameter that it does not have'() {
        when:
        scope().input('missing')

        then:
        thrown(NullPointerException)
        0 * _
    }

    def 'a premise for a parameter reads the parameter with its name'() {
        def root = node(inputs: inputs(input('settings', type('Settings'))))
        def premise = Premise.input('settings', type('Settings'))
        def value = new Expr(type('Settings'), 'settings', Optional.empty())

        expect:
        builder.given(root, premise, scope(null, '', [settings: value])).is(value)
    }

    def 'the goal of an argument by name is built from its parameter'() {
        def needed = node(number: 1)
        settle(needed, [Premise.source(type('int'))] as Premise[])
        def root = node(inputs: inputs(input('id', type('int'))))
        def premise = Premise.input('id', type('String'))
        def value = new Expr(type('int'), 'id', Optional.empty())

        when:
        def argument = builder.operand(root, new Operand(premise, Optional.of(needed)), scope(null, '', [id: value]))

        then:
        0 * _

        expect:
        argument.step.get().operands == [value]
    }
}
