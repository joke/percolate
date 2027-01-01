package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.accessor.Read
import io.github.joke.percolate.spi.conversion.Rule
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
    TypeShapes shapes = Mock()
    BodyGoals bodies = new BodyGoals(shapes)
    @Subject
    GoalFactory factory = new GoalFactory(ctx, new TypeDepth(Stub(Types)), bodies)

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

        def rest = factory.after(goal, Read.withoutMember('get', 1, CODE, type('List', type('A'))))

        expect:
        rest.source() == Optional.of(type('List', type('A')))
        rest.path == ['b']
        rest.caller.empty
        rest.ceiling == 2
    }

    def 'a member has its own declaration, and the caller and the ceiling of its place'() {
        def parent = key(caller: caller, inputs: parameters, ceiling: 3, chain: GoalKey.Chain.STEP)

        def child = factory.member(parent, binding(path: ['person']), type('N'))

        expect:
        child.source() == Optional.of(type('Person'))
        child.caller == Optional.of(caller)
        child.ceiling == 3
        child.chain == GoalKey.Chain.NO_STEP
        factory.member(key(ceiling: 1), binding(), type('List', type('A'))).ceiling == 2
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

    def 'Java accepts a source as a type if it is assignable'() {
        when:
        def accepted = factory.accepts(key(source: type('A')), type('B'))
        def nothing = factory.accepts(key(), type('B'))

        then:
        1 * ctx.isAssignable(type('A'), type('B')) >> true
        0 * _

        expect:
        accepted
        !nothing
    }

    def 'a structural goal passes no premise'() {
        def goal = key(source: type('A'), binding: binding(members: [name: binding()]))

        when:
        def passed = factory.isPassed(goal, rule('r'), Premise.from(type('A')))

        then:
        0 * _

        expect:
        !passed
    }

    def 'an argument of a call takes what Java accepts, and each other premise only what fits'() {
        def goal = key(source: type('A'))
        def called = ruleOf(Rule.Kind.CALL)

        when:
        def argument = factory.isPassed(goal, called, Premise.from(type('B')))
        def operand = factory.isPassed(goal, rule('r'), Premise.from(type('B')))

        then:
        1 * ctx.isAssignable(type('A'), type('B')) >> true
        1 * ctx.fits(type('A'), type('B')) >> false
        0 * _

        expect:
        argument
        !operand
    }

    def 'a from premise needs a goal only if the source is not passed'() {
        def goal = key(source: type('A'))

        when:
        def passed = factory.premiseGoal(goal, rule('r'), Premise.from(type('A')))
        def converted = factory.premiseGoal(goal, ruleOf(Rule.Kind.WRAP), Premise.from(type('B')))

        then:
        1 * ctx.fits(type('A'), type('A')) >> true
        1 * ctx.fits(type('A'), type('B')) >> false
        0 * _

        expect:
        passed.empty
        converted == Optional.of(factory.to(goal, type('B')))
    }

    def 'the value that a conversion needs is a step of a chain'() {
        def goal = key(source: type('A'))

        when:
        def step = factory.step(goal, rule('r'), type('B'))

        then:
        0 * _

        expect:
        step.target() == type('B')
        step.chain == GoalKey.Chain.STEP
    }

    def 'a value that needs no conversion or call is no step of a chain'() {
        expect:
        factory.step(key(source: type('A')), ruleOf(Rule.Kind.WRAP), type('B')).chain == GoalKey.Chain.NO_STEP
    }

    def 'the text that a method reads is made without a conversion if the source is no text: #source'() {
        when:
        def step = factory.step(key(source: type(source)), ruleOf(Rule.Kind.CALL), type('String'))

        then:
        1 * ctx.isType({ it.type.toString() == 'String' }, 'java.lang.String') >> true
        1 * ctx.isType({ it.type.toString() == source }, 'java.lang.String') >> isString
        0 * _

        expect:
        step.chain == chain

        where:
        source | isString | chain
        'A'    | false    | GoalKey.Chain.TEXT_STEP
        'B'    | true     | GoalKey.Chain.STEP
    }

    def 'a text of the author is the source of its own goal, with the options that the rule did not use'() {
        def used = DirectiveInput.scalar('defaultValue', 'x', Subjects.none())
        def other = DirectiveInput.scalar('format', 'y', Subjects.none())
        def goal = key(source: type('A'), inputs: parameters, binding: binding(options: [used, other]))
        def coalesce = rule('coalesce').withConsumed([used] as Set)

        def child = factory.premiseGoal(goal, coalesce, Premise.text('fallback', type('String'), type('T'), 'x')).get()

        expect:
        child.source() == Optional.of(type('String'))
        child.target() == type('T')
        child.options() == [other]
        child.inputs == inputs(zone)
        child.path == []
        child.chain == GoalKey.Chain.NO_STEP
    }

    def 'a premise of the kind #kind has its goal'() {
        def goal = key(binding: binding(members: [name: binding()]), inputs: parameters)

        expect:
        factory.premiseGoal(goal, rule('r'), premise) == expected(factory, bodies, goal)

        where:
        kind      | premise                               | expected
        'EACH'    | Premise.each(type('E'), type('T'))    | { f, b, g -> Optional.of(b.element(g, type('E'), type('T'))) }
        'PRESENT' | Premise.present(type('C'), type('T')) | { f, b, g -> Optional.of(b.content(g, type('C'), type('T'))) }
        'MEMBER'  | Premise.member('name', type('T'))     | { f, b, g -> Optional.of(f.member(g, binding(), type('T'))) }
        'unbound' | Premise.member('other', type('T'))    | { f, b, g -> Optional.empty() }
        'SOURCE'  | Premise.source(type('T'))             | { f, b, g -> Optional.empty() }
        'NAMED'   | Premise.named('n', type('T'), 'k')    | { f, b, g -> Optional.empty() }
    }

    def 'the value of the argument of a default is marked, and the value of another member is not: #name'() {
        def member = key(target: type('T'))

        expect:
        factory.fed(member, name).defaulted == defaulted

        where:
        name         | defaulted
        '<argument>' | true
        'name'       | false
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

    def 'a goal for another type takes nothing of the place of its parent but what it names: #name'() {
        def parent = key(source: type('A'), path: ['x'], inputs: parameters, caller: caller, defaulted: true,
                chain: GoalKey.Chain.STEP, binding: binding(path: ['p']))
                .toBuilder().returnedBy(Optional.of('conv')).build()

        def child = make(factory, bodies, parent)

        expect:
        child.target() == type('T')
        child.chain == GoalKey.Chain.NO_STEP
        child.path == path
        child.returnedBy == returnedBy

        where:
        name      | make                                                        | path  | returnedBy
        'to'      | { f, b, g -> f.to(g, type('T')) }                              | ['x'] | Optional.of('conv')
        'element' | { f, b, g -> b.element(g, type('E'), type('T')) }              | []    | Optional.empty()
        'content' | { f, b, g -> b.content(g, type('C'), type('T')) }              | []    | Optional.of('conv')
    }

    def 'the rest of a path is no step of a chain'() {
        def goal = key(path: ['a'], chain: GoalKey.Chain.STEP)

        expect:
        factory.after(goal, Read.withoutMember('get', 1, CODE, type('A'))).chain == GoalKey.Chain.NO_STEP
    }

    def 'the goal of a read from a present value has no declarations, and only the ambient inputs'() {
        def goal = key(source: type('P'), path: ['name'], target: type('T'), ceiling: 1,
                inputs: inputs(person, zone), binding: binding(members: [x: binding()]))

        when:
        def absent = factory.absent(goal, nullable('A'), type('List', type('B')))

        then:
        0 * _

        expect:
        verifyAll(absent) {
            source() == Optional.of(nullable('A'))
            target() == type('List', type('B'))
            path == []
            binding == Binding.NONE
            inputs == inputs(zone)
            chain == GoalKey.Chain.NO_STEP
            caller.empty
            ceiling == 2
        }
    }

    def 'the text of the author has no path and is no step, whatever its parent is'() {
        def parent = key(source: type('A'), path: ['x'], chain: GoalKey.Chain.STEP)

        def child = factory.text(parent, rule('r'), Premise.text('fallback', type('String'), type('T'), 'x'))

        expect:
        child.target() == type('T')
        child.path == []
        child.chain == GoalKey.Chain.NO_STEP
    }

    def 'a declared target has the path below its parameter, no caller and the depth of its type'() {
        def goal = factory.declared(binding(path: ['person', 'name'], bound: true), type('List', type('T')), parameters)

        expect:
        goal.path == ['name']
        goal.caller.empty
        goal.ceiling == 2
        goal.chain == GoalKey.Chain.NO_STEP
        goal.inputs == inputs(zone)
    }

    def 'a binding with a branch is known, and its goal has the branch and no option of a named method'() {
        def option = DirectiveInput.scalar('format', 'x', Subjects.none())
        def branch = DirectiveInput.structured('@MapSubtype', [source: 'a.B', target: 'a.C'], Subjects.none())
        def declared = binding(options: [option], path: ['zone'], bound: true)
                .withUsing(Optional.of('unknown')).withBranches([branch])

        def goal = factory.root(caller, type('Target'), declared, parameters)

        expect:
        factory.known(declared).is(declared)
        factory.known(binding(path: ['a']).withBranches([branch])).branches == [branch]
        goal.branches() == [branch]
        goal.options() == []
        goal.using() == Optional.of('unknown')
    }

    def 'the premise #name gives a goal of its own'() {
        def goal = key(source: type('Person'), target: type('Target'))
        def rule = Rule.of(Rule.Kind.BRANCH, 'b', 1, CODE, premise)

        expect:
        factory.premiseGoal(goal, rule, premise) == Optional.of(expected)

        where:
        name        | premise                                  || expected
        'branch'    | Premise.branch('branch1', type('Sub'), type('Sub')) || key(source: type('Sub'), target: type('Sub'))
        'otherwise' | Premise.otherwise(type('Target'), 'why') || key(source: type('Person'), target: type('Target'))
    }

    def 'the goal behind a source path keeps the branches'() {
        def branch = DirectiveInput.structured('@MapSubtype', [:], Subjects.none())
        def goal = key(path: ['a'], binding: binding(path: ['o', 'a'], bound: true).withBranches([branch]))

        expect:
        factory.after(goal, Read.withoutMember('get', 1, CODE, type('A'))).branches() == [branch]
    }


    def 'a goal with arguments by name keeps all inputs and takes no implicit source: #cause'() {
        def declared = binding(bound: true).withUsing(Optional.of('f'))

        when:
        def goal = asRoot ? factory.root(caller, type('Target'), declared, parameters) :
                factory.declared(declared, type('Target'), parameters)

        then:
        0 * _

        expect:
        goal.source().empty
        goal.inputs == parameters
        goal.binding == declared
        goal.hasNamedArguments()

        where:
        cause              | asRoot
        'the return value' | true
        'a target'         | false
    }

    def 'a nested target with arguments by name has the inputs of the method'() {
        def declared = binding(bound: true).withUsing(Optional.of('f'))
        def parent = key(inputs: parameters, caller: caller)

        expect:
        verifyAll(factory.member(parent, declared, type('Target'))) {
            inputs == parameters
            it.caller == Optional.of(this.caller)
            hasNamedArguments()
        }
    }

    def 'a parameter that Java accepts needs no goal'() {
        def premise = Premise.input('person', type('Person'))

        when:
        def argument = factory.argumentByName(key(inputs: parameters), premise)

        then:
        1 * ctx.isAssignable(type('Person'), type('Person')) >> true
        0 * _

        expect:
        argument.empty
    }

    def 'a parameter of another type has a goal of its own, with the parameter as its source'() {
        def premise = Premise.input('person', type('Name'))
        def goal = key(inputs: parameters, caller: caller, binding: binding(bound: true).withUsing(Optional.of('f'))).toBuilder()
                .path(['nested'])
                .build()

        when:
        def argument = factory.argumentByName(goal, premise).get()

        then:
        1 * ctx.isAssignable(type('Person'), type('Name')) >> false
        0 * _

        expect:
        verifyAll(argument) {
            source() == Optional.of(type('Person'))
            target() == type('Name')
            binding == Binding.NONE
            inputs == inputs(zone)
            it.caller == Optional.of(this.caller)
            path == []
        }
    }

    def 'the goal of an argument can use the types of the parameter and of the named method: #cause'() {
        def parameters = inputs(input('p', source))
        def premise = Premise.input('p', demanded)

        when:
        def argument = factory.argumentByName(key(inputs: parameters), premise).get()

        then:
        1 * ctx.isAssignable(source, demanded) >> false
        0 * _

        expect:
        argument.ceiling == 3

        where:
        cause               | source                                | demanded
        'a deep source'     | type('List', type('List', type('A'))) | type('B')
        'a deep parameter'  | type('A')                             | type('List', type('List', type('B')))
    }

    def 'a premise by name is that of an argument'() {
        def premise = Premise.input('person', type('Name'))
        def goal = key(inputs: parameters)

        when:
        def argument = factory.unscopedGoal(goal, rule('r'), premise)

        then:
        1 * ctx.isAssignable(type('Person'), type('Name')) >> false
        0 * _

        expect:
        argument.get().target() == type('Name')
    }

    def 'the argument of a default is marked in the goal of its member'() {
        def declared = binding(members: [(Goal.ARGUMENT): binding(path: ['person'], bound: true)])

        expect:
        factory.memberGoal(key(binding: declared, inputs: parameters), Premise.member(Goal.ARGUMENT, type('Name')))
                .get().defaulted
    }

    def 'a name that no parameter has gives no goal'() {
        expect:
        factory.argumentByName(key(inputs: parameters), Premise.input('other', type('Name'))).empty
    }
    private static Rule ruleOf(final Rule.Kind kind) {
        Rule.of(kind, 'r', 1, CODE)
    }
}
