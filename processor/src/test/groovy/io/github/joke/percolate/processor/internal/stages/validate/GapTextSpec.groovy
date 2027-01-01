package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.internal.stages.expand.NamedCalls
import io.github.joke.percolate.spi.method.CallableMethods
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.method.ThisReceiver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.type
import static javax.lang.model.element.Modifier.PRIVATE
import static javax.lang.model.element.Modifier.STATIC

/**
 * The words for a gap.
 */
@Tag('unit')
class GapTextSpec extends Specification {

    MapperContext context = Mock()
    UnreachedGoals unreached = Mock()
    NamedCalls calls = Mock()
    @Subject
    GapText words = new GapText(new UnreachedGoals(new PlanWalk()), calls)

    def mapping = method('map', type('T').type, param('a', type('A').type))

    static GapChain.Link link(final goal, final Spot spot = Spot.root('map(A)')) {
        new GapChain.Link(goal, spot, Optional.empty())
    }

    def 'a source is to be removed if only a call by name can use the method: hasSource #sourced, onlyByName #only'() {
        GapText spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk()), calls])
        def goal = node(source: type('A'), binding: binding(path: ['a'], bound: true).withUsing(Optional.of('conv')))
        def subject = plan(mapping, node())

        when:
        def advice = spied.withoutSource(context, subject, goal)

        then:
        1 * spied.hasSource(goal.goal) >> sourced
        (sourced ? 1 : 0) * spied.takesOnlyByName(context, subject, goal.goal, 'conv') >> only
        (sourced && only ? 1 : 0) * spied.options(goal.goal) >> ' and more'
        1 * spied._
        0 * _

        expect:
        advice == Optional.ofNullable(expected)

        where:
        sourced | only  | expected
        true    | true  | "Remove source and more from @Map, so that 'conv' gets the parameters of the mapper method by their names"
        true    | false | null
        false   | true  | null
    }

    def 'a goal without a named method has nothing to remove'() {
        expect:
        words.withoutSource(context, plan(mapping, node()), node(source: type('A'))).empty
    }

    def 'a binding has a source at the target or below it for a default: #cause'() {
        expect:
        words.hasSource(goal.goal) == expected

        where:
        cause         | goal                                                                  | expected
        'a source'    | node(source: type('A'))                                               | true
        'a default'   | node(binding: binding(members: [(Goal.ARGUMENT): binding(path: ['a'])])) | true
        'neither'     | node()                                                                | false
    }

    def 'only a call by name can use a method that takes no source: source #source, name #name'() {
        def goal = node(source: type('A'), target: type('T')).goal
        def subject = plan(mapping, node())
        ResolveCtx resolveCtx = Mock()

        when:
        def result = words.takesOnlyByName(context, subject, goal, 'conv')

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * calls.takesSource('conv', type('T'), subject.inputs, resolveCtx) >> source
        (source ? 0 : 1) * calls.takesByName('conv', type('T'), subject.inputs, subject.method, resolveCtx) >> name
        0 * _

        expect:
        result == expected

        where:
        source | name  | expected
        true   | true  | false
        false  | true  | true
        false  | false | false
    }

    def 'the options for the source are removed with it: #cause'() {
        expect:
        words.options(goal.goal) == expected

        where:
        cause       | goal                                                                                     | expected
        'none'      | node(source: type('A'))                                                                  | ''
        'an option' | node(binding: binding(options: [Stub(DirectiveInput)]).withUsing(Optional.of('conv'))) | ' and the options that need it'
        'a default' | node(binding: binding(members: [(Goal.ARGUMENT): binding(path: ['a'])]))                 | ' and the options that need it'
    }

    def 'the target that a strategy names is the parameter at an argument'() {
        def spot = Spot.root('map(A)').member('x')

        expect:
        words.targetOfArgument(spot) == ''
        words.targetOfArgument(new Spot('map(A)', [], ['x'], ['x'], true, 'p')) ==
                '. Here, "the target" means the parameter \'p\' of the method that using names'
    }

    def 'a missing conversion names the types and the place'() {
        def gap = link(node(source: type('B'), target: type('C')), Spot.root('map(A)').member('x'))

        expect:
        words.noConversion(plan(mapping, node()), gap) == "no conversion from B to C for the target 'x'"
        words.addMethod(gap) == "Add a method such as 'C convert(B source)'"
        words.addMethod(link(node(target: type('C')))) == "Add a method such as 'C convert()'"
    }

    def 'the text of a named method names the source, the target and each method of the name'() {
        GapText spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk()), calls])
        def gap = link(node(source: type('A')))
        def subject = plan(mapping, node())

        when:
        def text = spied.misfit(context, subject, gap, 'conv')

        then:
        1 * spied.noConversion(subject, gap) >> 'no conversion'
        1 * spied.methods(context, 'conv') >> "'conv(B)' returns C"
        1 * spied._
        0 * _

        expect:
        text == "no conversion with using = \"conv\": 'conv(B)' returns C"
    }

    def 'the text names the declared source of the target: #path'() {
        def declared = binding(members: [x: binding(path: ['a', 'b']), y: binding(members: [(Goal.ARGUMENT): binding(path: ['c'])]), z: binding()])

        expect:
        words.sourceOf(declared, new Spot('m', [], path, path, true)) == text

        where:
        path          | text
        ['x']         | " (source 'a.b')"
        ['y']         | " (source 'c')"
        ['z']         | ''
        ['no']        | ''
        ['x', 'deep'] | ''
    }

    def 'an element of a target has no declared source'() {
        def declared = binding(members: [x: binding(path: ['a'])])

        expect:
        words.sourceOf(declared, new Spot('m', ['element'], ['x'], ['x'], true)) == ''
    }

    def 'a method that the generated class cannot call says why: #modifiers'() {
        ResolvedMethod unusable = Mock()
        ExecutableElement element = Mock()

        when:
        def reason = words.whyUnusable(unusable)

        then:
        1 * unusable.method >> element
        1 * element.modifiers >> modifiers
        0 * _

        expect:
        reason == expected

        where:
        modifiers        | expected
        [PRIVATE] as Set | 'is private'
        [STATIC] as Set  | 'is static'
        [] as Set        | 'is not visible to the generated class'
    }

    def 'a missing conversion names the first unusable method that would give it: #found'() {
        ResolveCtx resolveCtx = Mock()
        ResolvedMethod other = Mock()
        ResolvedMethod hidden = Mock()
        ExecutableElement element = Mock()
        Name name = Mock()
        def source = type('A')
        def goal = node(source: source)
        GapText spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk()), calls])

        when:
        def text = spied.unusable(context, goal)

        then:
        1 * context.unusableMethods >> [other, hidden]
        (1.._) * context.resolveCtx >> resolveCtx
        1 * spied.converts(other, source, goal.goal.target, resolveCtx) >> false
        1 * spied.converts(hidden, source, goal.goal.target, resolveCtx) >> found
        asked * spied.whyUnusable(hidden) >> 'is private'
        asked * hidden.method >> element
        asked * hidden.parameterTypes >> []
        asked * element.simpleName >> name
        asked * name.toString() >> 'conv'
        1 * spied._
        0 * _

        expect:
        text == expected

        where:
        found | asked | expected
        true  | 1     | ". The method 'conv()' is private, so percolate does not call it"
        false | 0     | ''
    }

    def 'a method converts if it takes the source and gives the target: #takes, #gives'() {
        ResolveCtx resolveCtx = Mock()
        ResolvedMethod candidate = Mock()
        def source = type('A')
        def target = type('B')
        TypeMirror parameter = Mock()
        TypeMirror returned = Mock()

        when:
        def result = words.converts(candidate, source, target, resolveCtx)

        then:
        1 * candidate.parameterTypes >> [parameter]
        1 * resolveCtx.isAssignableType(source) { it.type.is(parameter) } >> takes
        (0..1) * candidate.returnType >> returned
        (0..1) * resolveCtx.isAssignableType({ it.type.is(returned) }, target) >> gives
        0 * _

        expect:
        result == (takes && gives)

        where:
        takes | gives
        true  | true
        true  | false
        false | true
    }

    def 'a target is below a spot of its own path or of a part above it: #path, #parts'() {
        expect:
        words.isAbove(new Spot('m', parts, path, path, true), ['a', 'b']) == expected

        where:
        path            | parts       | expected
        []              | []          | true
        ['a']           | []          | true
        ['a', 'b']      | []          | true
        ['b']           | []          | false
        ['a', 'c']      | []          | false
        ['a', 'b', 'c'] | []          | false
        ['a']           | ['element'] | false
    }

    def 'the named method of a binding above the gap is named: #above'() {
        def spot = new Spot('map', [], [], [], true)
        def gap = new Spot('map', parts, ['v'], parts ? [] : ['v'], true)
        def plain = node(source: type('A'))
        def bound = node(number: 1, binding: binding().withUsing(Optional.of('conv')))
        def position = new Spot('map', [], ['v'], ['v'], true)
        GapText spied = Spy(constructorArgs: [unreached, calls])

        when:
        def text = spied.named(context, link(plain, spot), gap)

        then:
        1 * unreached.below(plain, spot) >> [(plain): spot, (bound): position]
        1 * spied.isAbove(spot, ['v']) >> true
        1 * spied.isAbove(position, ['v']) >> above
        asked * spied.methods(context, 'conv') >> 'the methods'
        1 * spied._
        0 * _

        expect:
        text == expected

        where:
        parts       | above | asked | expected
        []          | true  | 1     | ". @Map names 'conv' with using: the methods"
        ['element'] | true  | 1     | ". @Map names 'conv' with using: the methods"
        []          | false | 0     | ''
    }

    def 'each method of a name is listed with its result, in the order of the texts'() {
        ResolveCtx resolveCtx = Mock()
        CallableMethods callables = Mock()
        def first = resolved(method('conv', type('R').type, param('a', type('B').type)))
        def second = resolved(method('conv', type('S').type, param('a', type('A').type)))
        GapText spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk()), calls])

        when:
        def text = spied.methods(context, 'conv')

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * context.callableMethods >> callables
        1 * callables.named('conv') >> Stream.of(
                new MethodCandidate(first, ThisReceiver.INSTANCE, [], Optional.empty()),
                new MethodCandidate(second, ThisReceiver.INSTANCE, [], Optional.empty()))
        1 * resolveCtx.typeUse(first.returnType, first.method) >> type('R')
        1 * resolveCtx.typeUse(second.returnType, second.method) >> type('S')
        1 * spied.typeParameters(first) >> ''
        1 * spied.typeParameters(second) >> ' and more'
        1 * spied._
        0 * _

        expect:
        text == "'conv(A)' returns S and more and 'conv(B)' returns R"
    }

    def 'a method with type parameters says that percolate does not fill them in: #parameters'() {
        ResolvedMethod candidate = Mock()
        ExecutableElement element = Mock()

        when:
        def text = words.typeParameters(candidate)

        then:
        1 * candidate.method >> element
        1 * element.typeParameters >> parameters
        0 * _

        expect:
        text == expected

        where:
        parameters                                            | expected
        []                                                    | ''
        [Stub(javax.lang.model.element.TypeParameterElement)] | ' and has type parameters, which percolate does not fill in'
    }
}
