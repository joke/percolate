package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions
import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.internal.stages.Specificity
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePathCheck
import io.github.joke.percolate.spi.Answer
import io.github.joke.percolate.spi.Decline
import io.github.joke.percolate.spi.RuleStrategy
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.util.Types
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The calls of a named method that the search selects.
 */
@Tag('unit')
class NamedCallsSpec extends Specification {

    RuleStrategy strategy = Mock()
    ResolveCtx ctx = Mock()
    SourcePathCheck sourcePaths = Mock()
    ParameterNames names = Mock()
    Specificity specificity = Mock()
    Suggestions suggestions = Mock()

    @Subject
    NamedCalls calls = new NamedCalls(new Answers([], [strategy]), sourcePaths, names, specificity, suggestions)

    static Rule rule(final Rule.Kind kind, final String result) {
        Rule.of(kind, result, 1, CODE, Premise.from(type('S'))).returning(type(result))
    }

    static Structure.Offer offer(final String result) {
        new Structure.Offer(Specification, rule(Rule.Kind.CALL, result))
    }

    def 'the results are those of the closest methods, else of all: #cause'() {
        NamedCalls spied = Spy(constructorArgs: [new Answers([], [strategy]), sourcePaths, names, specificity, suggestions])
        NamedCase named = Mock()
        def goal = calls.goal('conv', Optional.of(type('S')), type('T'), inputs())
        def one = offer('A')
        def two = offer('B')
        def found = closest ? [two] : []

        when:
        def results = spied.results('conv', type('S'), type('T'), inputs(), ctx)

        then:
        1 * spied.goal('conv', Optional.of(type('S')), type('T'), inputs()) >> goal
        1 * spied.offers(goal, ctx) >> Stream.of(one, two)
        1 * spied.namedCase(ctx) >> named
        1 * named.closest(type('S'), [one, two]) >> found
        1 * named.preferred(found) >> found
        (closest ? 0 : 1) * named.preferred([one, two]) >> [one, two]
        1 * spied.resultTypes(closest ? [two] : [one, two]) >> expected.collect { type(it) }
        1 * spied._
        0 * _

        expect:
        results == expected.collect { type(it) }

        where:
        cause                   | closest | expected
        'one is closest'        | true    | ['B']
        'none takes the source' | false   | ['A', 'B']
    }

    def 'by name, the results are those of the selection by name'() {
        NamedCalls spied = Spy(constructorArgs: [new Answers([], [strategy]), sourcePaths, names, specificity, suggestions])
        NamedCase named = Mock()
        def goal = calls.goalByName('conv', type('T'), inputs())
        def one = offer('A')

        when:
        def results = spied.resultsByName('conv', type('T'), inputs(), ctx)

        then:
        1 * spied.goalByName('conv', type('T'), inputs()) >> goal
        1 * spied.offers(goal, ctx) >> Stream.of(one)
        1 * spied.namedCase(ctx) >> named
        1 * named.byName(goal, [one]) { it != null } >> [one]
        1 * spied.resultTypes([one]) >> [type('A')]
        1 * spied._
        0 * _

        expect:
        results == [type('A')]
    }

    def 'each result type is listed once'() {
        expect:
        calls.resultTypes([offer('A'), offer('A'), offer('B')]) == [type('A'), type('B')]
    }

    def 'a goal by name has no source and says that the arguments are named'() {
        expect:
        verifyAll(calls.goalByName('conv', type('T'), inputs())) {
            source().empty
            using() == Optional.of('conv')
            hasNamedArguments()
            path == []
            binding == new Binding([], [:], [], true, [] as Set).withUsing(Optional.of('conv'))
        }
    }

    def 'the goal has the named method, the source, the target and the inputs'() {
        when:
        def goal = calls.goal('conv', Optional.of(type('S')), type('T'), inputs())

        then:
        0 * _

        expect:
        verifyAll(goal) {
            using() == Optional.of('conv')
            source() == Optional.of(type('S'))
            target() == type('T')
            inputs == inputs()
            chain == GoalKey.Chain.NO_STEP
            path == []
            caller.empty
        }
    }

    def 'only the calls that the strategies offer count'() {
        def goal = calls.goal('conv', Optional.of(type('S')), type('T'), inputs())
        Answer refusal = Refusal.at { Optional.of('no') }
        Answer declined = Decline.of('route', 'no')

        when:
        def offers = calls.offers(goal, ctx).toList()

        then:
        1 * strategy.rules(goal, ctx) >> Stream.of(rule(Rule.Kind.CALL, 'A'), rule(Rule.Kind.USE, 'B'), refusal, declined)
        0 * _

        expect:
        offers*.rule*.result == [Optional.of(type('A'))]
        offers*.strategy == [strategy.getClass()]
    }

    def 'a method takes a source if the strategies offer a call without names: #cause'() {
        NamedCalls spied = Spy(constructorArgs: [new Answers([], [strategy]), sourcePaths, names, specificity, suggestions])
        def goal = calls.goal('conv', Optional.empty(), type('T'), inputs())

        when:
        def takes = spied.takesSource('conv', type('T'), inputs(), ctx)

        then:
        1 * spied.goal('conv', Optional.empty(), type('T'), inputs()) >> goal
        1 * spied.offers(goal, ctx) >> offered.stream()
        1 * spied._
        0 * _

        expect:
        takes == expected

        where:
        cause    | offered      | expected
        'one'    | [offer('A')] | true
        'none'   | []           | false
    }

    def 'names give the arguments if candidates have one set of names and none is the generated method: #cause'() {
        NamedCalls spied = Spy(constructorArgs: [new Answers([], [strategy]), sourcePaths, names, specificity, suggestions])
        Arguments arguments = Mock()
        ResolvedMethod generated = Mock()
        def goal = calls.goalByName('conv', type('T'), inputs())
        def one = offer('A')
        def found = candidates ? [one] : []

        when:
        def takes = spied.takesByName('conv', type('T'), inputs(), generated, ctx)

        then:
        1 * spied.goalByName('conv', type('T'), inputs()) >> goal
        1 * spied.arguments { it != null } >> arguments
        1 * spied.offers(goal, ctx) >> Stream.of(one)
        1 * arguments.candidates(goal, [one]) >> found
        (candidates ? 1 : 0) * arguments.isMixed(found) >> mixed
        (candidates && !mixed ? 1 : 0) * spied.isCallOf(one, generated) >> itself
        1 * spied._
        0 * _

        expect:
        takes == expected

        where:
        cause                  | candidates | mixed | itself | expected
        'a candidate'          | true       | false | false  | true
        'no candidate'         | false      | false | false  | false
        'two sets of names'    | true       | true  | false  | false
        'the generated method' | true       | false | true   | false
    }

    def 'a call is one of the method that its rule names'() {
        def candidate = call(method('conv', type('R').type))
        def offered = new Structure.Offer(Specification, rule(Rule.Kind.CALL, 'R').calling(candidate))

        expect:
        calls.isCallOf(offered, candidate.method)
        !calls.isCallOf(offered, call(method('other', type('R').type)).method)
        !calls.isCallOf(offer('R'), candidate.method)
    }

    def 'the arguments refuse with the rules of the calls'() {
        expect:
        calls.arguments(new CallRules(ctx, names)) != null
    }

    def 'the results come out of the selection with the rules of the calls'() {
        def candidate = call(method('conv', type('A').type))
        def offered = Rule.of(Rule.Kind.CALL, 'conv', 1, CODE, Premise.from(type('S')))
                .calling(candidate)
                .returning(type('A'))

        when:
        def results = new NamedCalls(new Answers([], [strategy]), sourcePaths, names, new Specificity(), suggestions)
                .results('conv', type('S'), type('T'), inputs(), ctx)

        then:
        1 * strategy.rules({ it.using() == Optional.of('conv') }, ctx) >> Stream.of(offered)
        1 * ctx.containerOf(type('S')) >> Optional.empty()
        _ * ctx.isSameType({ it.toString() == 'S' }) { it.toString() == 'S' } >> true
        0 * _

        expect:
        results == [type('A')]
    }

    def 'by name, the results come out of the selection with the refusals of the arguments'() {
        def offered = Rule.of(Rule.Kind.CALL, 'conv', 1, CODE, Premise.input('a', type('A')))
                .calling(call(method('conv', type('R').type)))
                .returning(type('R'))

        when:
        def results = new NamedCalls(new Answers([], [strategy]), sourcePaths, names, new Specificity(), suggestions)
                .resultsByName('conv', type('T'), inputs(input('a', type('A'))), ctx)

        then:
        1 * strategy.rules({ it.hasNamedArguments() }, ctx) >> Stream.of(offered)
        _ * names.unknown(offered.call.get().method.method) >> Optional.empty()
        _ * ctx.fits(type('A'), type('A')) >> true
        _ * ctx.isSameType({ it.toString() == 'A' }) { it.toString() == 'A' } >> true
        _ * ctx.types() >> Stub(Types)
        0 * _

        expect:
        results == [type('R')]
    }

    def 'the selection is that of the named case'() {
        expect:
        calls.namedCase(ctx) != null
    }
}
