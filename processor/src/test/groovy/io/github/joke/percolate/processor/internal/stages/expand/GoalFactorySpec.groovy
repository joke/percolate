package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Read
import io.github.joke.percolate.spi.Rule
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
    @Subject
    GoalFactory factory = new GoalFactory(ctx, new TypeDepth(Stub(Types)), shapes)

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

    def 'an element has its own source, only the ambient inputs and no caller'() {
        def parent = key(path: ['x'], inputs: parameters, caller: caller, chain: GoalKey.Chain.STEP)

        def child = factory.element(parent, type('E'), type('T'))

        expect:
        child.source() == Optional.of(type('E'))
        child.path == []
        child.target() == type('T')
        child.inputs == inputs(zone)
        child.binding.is(Binding.NONE)
        child.caller.empty
        child.chain == GoalKey.Chain.NO_STEP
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
        1 * ctx.isType({ it.toString() == 'String' }, 'java.lang.String') >> true
        1 * ctx.isType({ it.toString() == source }, 'java.lang.String') >> isString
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
        factory.premiseGoal(goal, rule('r'), premise) == expected(factory, goal)

        where:
        kind      | premise                               | expected
        'EACH'    | Premise.each(type('E'), type('T'))    | { f, g -> Optional.of(f.element(g, type('E'), type('T'))) }
        'PRESENT' | Premise.present(type('C'), type('T')) | { f, g -> Optional.of(f.content(g, type('C'), type('T'))) }
        'MEMBER'  | Premise.member('name', type('T'))     | { f, g -> Optional.of(f.member(g, binding(), type('T'))) }
        'unbound' | Premise.member('other', type('T'))    | { f, g -> Optional.empty() }
        'SOURCE'  | Premise.source(type('T'))             | { f, g -> Optional.empty() }
        'NAMED'   | Premise.named('n', type('T'), 'k')    | { f, g -> Optional.empty() }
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

    def 'an element of a defaulted value feeds no default itself'() {
        def goal = key(source: type('List', type('A')), defaulted: true, inputs: parameters)

        expect:
        !factory.element(goal, type('A'), type('C')).defaulted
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

        def child = make(factory, parent)

        expect:
        child.target() == type('T')
        child.chain == GoalKey.Chain.NO_STEP
        child.path == path
        child.returnedBy == returnedBy

        where:
        name      | make                                                        | path  | returnedBy
        'to'      | { f, g -> f.to(g, type('T')) }                              | ['x'] | Optional.of('conv')
        'element' | { f, g -> f.element(g, type('E'), type('T')) }              | []    | Optional.empty()
        'content' | { f, g -> f.content(g, type('C'), type('T')) }              | []    | Optional.of('conv')
    }

    def 'the rest of a path is no step of a chain'() {
        def goal = key(path: ['a'], chain: GoalKey.Chain.STEP)

        expect:
        factory.after(goal, new Read('get', 1, CODE, type('A'))).chain == GoalKey.Chain.NO_STEP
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

    def 'the content of a named method is nullable if the target takes a null content: #takes'() {
        def goal = key(binding: binding().withUsing(Optional.of('conv')), target: nullable('T'))

        when:
        def content = factory.contentTarget(goal, type('T'))

        then:
        1 * shapes.takesNull(nullable('T'), type('T')) >> takes
        0 * _

        expect:
        content == (takes ? nullable('T') : type('T'))

        where:
        takes << [true, false]
    }

    def 'the content of a goal without a name is as the rule declares it'() {
        expect:
        factory.contentTarget(key(target: nullable('T')), type('T')) == type('T')
    }

    private static Rule ruleOf(final Rule.Kind kind) {
        Rule.of(kind, 'r', 1, CODE)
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

    def 'the goal of a branch has the subtype, keeps the caller and has only the ambient inputs'() {
        def branch = DirectiveInput.structured('@MapSubtype', [:], Subjects.none())
        def goal = key(source: type('Person'), target: nullable('Target'), caller: caller, inputs: parameters,
                binding: binding().withBranches([branch]), ceiling: 1)

        def needed = factory.branch(goal, type('Sub'), type('Narrow'))

        expect:
        needed.source() == Optional.of(type('Sub'))
        needed.target() == nullable('Narrow')
        needed.binding.is(Binding.NONE)
        needed.inputs == inputs(zone)
        needed.caller == Optional.of(caller)
        needed.path == []
    }

    def 'the goal for a value without a branch is the same goal without its branches'() {
        def branch = DirectiveInput.structured('@MapSubtype', [:], Subjects.none())
        def declared = binding().withUsing(Optional.of('x'))
        def goal = key(source: type('Person'), caller: caller, inputs: parameters,
                binding: declared.withBranches([branch]))

        expect:
        factory.otherwise(goal) == key(source: type('Person'), caller: caller, inputs: parameters, binding: declared)
        factory.otherwise(key(binding: binding(path: ['a'], bound: true).withBranches([branch]))).binding.is(Binding.NONE)
    }

    def 'the premise #name gives a goal of its own'() {
        def goal = key(source: type('Person'), target: type('Target'))
        def rule = Rule.of(Rule.Kind.BRANCH, 'b', 1, CODE, premise)

        expect:
        factory.premiseGoal(goal, rule, premise) == Optional.of(expected)

        where:
        name        | premise                                  || expected
        'branch'    | Premise.branch(type('Sub'), type('Sub')) || key(source: type('Sub'), target: type('Sub'))
        'otherwise' | Premise.otherwise(type('Target'), 'why') || key(source: type('Person'), target: type('Target'))
    }

    def 'the goal behind a source path keeps the branches'() {
        def branch = DirectiveInput.structured('@MapSubtype', [:], Subjects.none())
        def goal = key(path: ['a'], binding: binding(path: ['o', 'a'], bound: true).withBranches([branch]))

        expect:
        factory.after(goal, new Read('get', 1, CODE, type('A'))).branches() == [branch]
    }
}
