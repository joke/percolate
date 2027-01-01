package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import javax.lang.model.util.Types
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The key of each goal that has a body of its own.
 */
@Tag('unit')
class BodyGoalsSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeShapes shapes = Mock()
    @Subject
    BodyGoals bodies = new BodyGoals(shapes)
    GoalFactory factory = new GoalFactory(ctx, new TypeDepth(Stub(Types)), bodies)

    def person = input('person', type('Person'))
    def zone = input('zone', type('Zone'), true)
    def parameters = inputs(person, zone)
    def caller = resolved(method('map', type('Target').type))

    def 'an element has its own source, only the ambient inputs and no caller'() {
        def parent = key(path: ['x'], inputs: parameters, caller: caller, chain: GoalKey.Chain.STEP)

        def child = bodies.element(parent, type('E'), type('T'))

        expect:
        child.source() == Optional.of(type('E'))
        child.path == []
        child.target() == type('T')
        child.inputs == inputs(zone)
        child.binding.is(Binding.NONE)
        child.caller.empty
        child.chain == GoalKey.Chain.NO_STEP
    }

    def 'an element of a defaulted value feeds no default itself'() {
        def goal = key(source: type('List', type('A')), defaulted: true, inputs: parameters)

        expect:
        !bodies.element(goal, type('A'), type('C')).defaulted
    }

    def 'the content of a source that can be absent replaces the implicit input'() {
        def parent = key(inputs: parameters, source: nullable('Person'))

        def child = bodies.content(parent, type('Person'), type('T'))

        expect:
        child.source() == Optional.of(type('Person'))
        child.inputs == inputs(input('person', type('Person')), zone)
        bodies.content(key(), type('Person'), type('T')).inputs == inputs()
    }

    def 'the content of a named method is nullable if the target takes a null content: #takes'() {
        def goal = key(binding: binding().withUsing(Optional.of('conv')), target: nullable('T'))

        when:
        def content = bodies.contentTarget(goal, type('T'))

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
        bodies.contentTarget(key(target: nullable('T')), type('T')) == type('T')
    }

    def 'the goal of a branch has the subtype, keeps the caller and has only the ambient inputs'() {
        def branch = DirectiveInput.structured('@MapSubtype', [:], Subjects.none())
        def goal = key(source: type('Person'), target: nullable('Target'), caller: caller, inputs: parameters,
                binding: binding().withBranches([branch]), ceiling: 1)

        def needed = bodies.branch(factory, goal, type('Sub'), type('Narrow'))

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
        bodies.otherwise(factory, goal) == key(source: type('Person'), caller: caller, inputs: parameters, binding: declared)
        bodies.otherwise(factory, key(binding: binding(path: ['a'], bound: true).withBranches([branch]))).binding.is(Binding.NONE)
    }

    def 'a premise with a variable has its goal, and a premise without a body variable has none'() {
        def goal = key(source: type('Person'), target: type('Target'))

        expect:
        bodies.goal(factory, goal, Premise.source(type('T'))).empty
        bodies.goal(factory, goal, Premise.branch('branch1', type('Sub'), type('Target'))) ==
                Optional.of(bodies.branch(factory, goal, type('Sub'), type('Target')))
        bodies.goal(factory, goal, Premise.otherwise(type('Target'), 'why')) ==
                Optional.of(bodies.otherwise(factory, goal))
    }
}
