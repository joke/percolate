package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Read
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import javax.lang.model.util.Types
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The key of each goal: a key takes from its parent only what its own answer can depend on.
 */
@Tag('unit')
class GoalFactorySpec extends Specification {

    ResolveCtx ctx = Mock()
    @Subject
    GoalFactory factory = new GoalFactory(ctx, new TypeDepth(Stub(Types)))

    def person = input('person', type('Person'))
    def zone = input('zone', type('Zone'), true)
    def parameters = inputs(person, zone)
    def caller = resolved(method('map', type('Target').type))

    def 'the root without a binding takes the only mapped parameter as its source'() {
        def root = factory.root(caller, type('Target'), Binding.NONE, parameters)

        expect:
        root.source() == Optional.of(type('Person'))
        root.caller == Optional.of(caller)
        root.inputs == inputs(zone)
        root.ceiling == 1
    }

    def 'the root with a declared binding has the declared source'() {
        def root = factory.root(caller, type('Target'), binding(path: ['zone', 'id'], bound: true), parameters)

        expect:
        root.source() == Optional.of(type('Zone'))
        root.path == ['id']
    }

    def 'the root with a constant has no source'() {
        def option = DirectiveInput.scalar('constant', 'x', Subjects.none())

        expect:
        factory.root(caller, type('Target'), binding(options: [option], bound: true), parameters).source().empty
    }

    def 'the ceiling of the root is the deepest type of the signature'() {
        def deep = inputs(input('a', type('List', type('List', type('A')))))

        expect:
        factory.signatureDepth(type('T'), deep) == 3
        factory.signatureDepth(type('List', type('A')), inputs()) == 2
    }

    def 'a structural target keeps all inputs and no direct source'() {
        def structural = binding(members: [name: binding()], path: ['person'])

        def goal = factory.declared(structural, type('T'), parameters)

        expect:
        goal.source().empty
        goal.path == []
        goal.inputs == parameters
        goal.binding.is(structural)
    }

    def 'only a binding with options or members is a part of the key'() {
        def option = DirectiveInput.scalar('zone', 'x', Subjects.none())
        def options = binding(options: [option])

        expect:
        factory.known(binding(path: ['a'])).is(Binding.NONE)
        factory.known(options).is(options)
    }

    def 'the same target from another source type'() {
        expect:
        factory.to(key(source: type('A')), type('B')) == key(source: type('A'), target: type('B'))
    }

    def 'the rest of a path starts at the value of one segment'() {
        def goal = key(path: ['a', 'b'], caller: caller, ceiling: 1)

        def rest = factory.after(goal, new Read('get', 1, CODE, type('List', type('A'))))

        expect:
        rest.source() == Optional.of(type('List', type('A')))
        rest.path == ['b']
        rest.caller.empty
        rest.ceiling == 2
    }

    def 'a member has its own declaration and the facts of its place'() {
        def parent = key(element: true, caller: caller, inputs: parameters, ceiling: 3)

        def child = factory.member(parent, 'name', binding(path: ['person']), type('N'))
        def argument = factory.member(parent, Goal.ARGUMENT, binding(), type('N'))

        expect:
        child.source() == Optional.of(type('Person'))
        child.element
        !child.argument
        child.caller == Optional.of(caller)
        child.ceiling == 3
        argument.argument
    }

    def 'an element has its own source and only the ambient inputs'() {
        def parent = key(path: ['x'], inputs: parameters, argument: true, caller: caller)

        def child = factory.element(parent, type('E'), type('T'))

        expect:
        child.source() == Optional.of(type('E'))
        child.path == []
        child.target() == type('T')
        child.inputs == inputs(zone)
        child.element
        !child.argument
        child.binding.is(Binding.NONE)
        child.caller == Optional.of(caller)
    }

    def 'the content of a source that can be absent replaces the implicit input'() {
        def parent = key(inputs: parameters, source: nullable('Person'))

        def child = factory.content(parent, type('Person'), type('T'))

        expect:
        child.source() == Optional.of(type('Person'))
        child.inputs == inputs(input('person', type('Person')), zone)
        factory.content(key(), type('Person'), type('T')).inputs == inputs()
    }

    def 'a source passes as a type only if it fits'() {
        when:
        def passes = factory.passes(key(source: type('A')), type('B'))
        def nothing = factory.passes(key(), type('B'))

        then:
        1 * ctx.fits(type('A'), type('B')) >> true
        0 * _

        expect:
        passes
        !nothing
    }

    def 'a structural goal passes no premise'() {
        def goal = key(source: type('A'), binding: binding(members: [name: binding()]))

        when:
        def passed = factory.isPassed(goal, Premise.from(type('A')))

        then:
        0 * _

        expect:
        !passed
    }

    def 'a from premise needs a goal only if the source is not passed'() {
        def goal = key(source: type('A'))

        when:
        def passed = factory.premiseGoal(goal, rule('r'), Premise.from(type('A')))
        def converted = factory.premiseGoal(goal, rule('r'), Premise.from(type('B')))

        then:
        1 * ctx.fits(type('A'), type('A')) >> true
        1 * ctx.fits(type('A'), type('B')) >> false
        0 * _

        expect:
        passed.empty
        converted == Optional.of(factory.to(goal, type('B')))
    }

    def 'a premise of the kind #kind has its goal'() {
        def goal = key(binding: binding(members: [name: binding()]), inputs: parameters)

        expect:
        factory.premiseGoal(goal, rule('r'), premise) == expected(factory, goal)

        where:
        kind      | premise                               | expected
        'EACH'    | Premise.each(type('E'), type('T'))    | { f, g -> Optional.of(f.element(g, type('E'), type('T'))) }
        'PRESENT' | Premise.present(type('C'), type('T')) | { f, g -> Optional.of(f.content(g, type('C'), type('T'))) }
        'MEMBER'  | Premise.member('name', type('T'))     | { f, g -> Optional.of(f.member(g, 'name', binding(), type('T'))) }
        'unbound' | Premise.member('other', type('T'))    | { f, g -> Optional.empty() }
        'SOURCE'  | Premise.source(type('T'))             | { f, g -> Optional.empty() }
        'NAMED'   | Premise.named('n', type('T'), 'k')    | { f, g -> Optional.empty() }
    }

    def 'the parameter of a called method raises the ceiling'() {
        def deep = type('List', type('List', type('A')))
        def called = rule('m', 1).calling(call(method('m', null)))

        when:
        def goal = factory.premiseGoal(key(source: type('S')), called, Premise.from(deep))

        then:
        1 * ctx.fits(type('S'), deep) >> false
        0 * _

        expect:
        goal.get().ceiling == 3
    }
}
