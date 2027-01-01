package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.Graphs
import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import java.util.function.Predicate
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.type

/** Whether steps lead from the source to the value that an excluded conversion needs. */
@Tag('unit')
class ExcludedRoutesSpec extends Specification {

    Answers answers = Mock()
    GoalFactory goals = Mock()
    SearchLimits limits = Mock()
    ResolveCtx ctx = Mock()
    Predicate<Rule> isStep = Mock()
    GoalKey goal = key(source: type('A'), target: type('C'))
    GoalKey needed = key(source: type('A'), target: type('B'))

    def 'one excluded conversion with a route is enough: #fed'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def first = conversion('B')
        def second = conversion('D')

        when:
        def exists = subject.exist(goal, [new Structure.Offer(RuleStrategy, first), new Structure.Offer(RuleStrategy, second)], isStep)

        then:
        1 * subject.isFed(goal, first, isStep) { it instanceof Set } >> false
        1 * subject.isFed(goal, second, isStep) { it instanceof Set } >> fed
        1 * subject._
        0 * _

        expect:
        exists == fed

        where:
        fed << [true, false]
    }

    def 'the source can be the value of the conversion itself'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def rule = conversion('B')

        when:
        def fed = subject.isFed(goal, rule, isStep, [] as Set)

        then:
        1 * subject.isWithinDepth(goal, rule) >> true
        1 * goals.isPassed(goal, rule, rule.premises[0]) >> true
        1 * subject._
        0 * _

        expect:
        fed
    }

    def 'else the value is asked for, one time for each type: #before, made #made'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def rule = conversion('B')
        def asked = before as Set

        when:
        def fed = subject.isFed(goal, rule, isStep, asked)

        then:
        1 * subject.isWithinDepth(goal, rule) >> true
        1 * goals.isPassed(goal, rule, rule.premises[0]) >> false
        times * goals.step(goal, rule, type('B')) >> needed
        times * subject.isMade(needed, isStep, asked) >> made
        1 * subject._
        0 * _

        expect:
        fed == expected

        where:
        before      | made  | times | expected
        []          | true  | 1     | true
        []          | false | 1     | false
        [type('B')] | true  | 0     | false
    }

    def 'a conversion beyond the depth limit has no route'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def rule = conversion('B')

        when:
        def fed = subject.isFed(goal, rule, isStep, [] as Set)

        then:
        1 * subject.isWithinDepth(goal, rule) >> false
        1 * subject._
        0 * _

        expect:
        !fed
    }

    def 'a rule that needs no value of a step has no route'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def rule = Rule.of(Rule.Kind.CONVERT, 'r', 1, CODE, Premise.source(type('B')))

        when:
        def fed = subject.isFed(goal, rule, isStep, [] as Set)

        then:
        1 * subject.isWithinDepth(goal, rule) >> true
        1 * subject._
        0 * _

        expect:
        !fed
    }

    def 'a value is made by a step that the source feeds: #step, fed #fed'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def rule = conversion('D')
        def asked = [] as Set

        when:
        def made = subject.isMade(needed, isStep, asked)

        then:
        1 * subject.rules(needed) >> Stream.of(rule)
        1 * isStep.test(rule) >> step
        (step ? 1 : 0) * subject.isFed(needed, rule, isStep, asked) >> fed
        1 * subject._
        0 * _

        expect:
        made == expected

        where:
        step  | fed   | expected
        true  | true  | true
        true  | false | false
        false | true  | false
    }

    def 'a conversion that demands a too deep type ends the search: #deep'() {
        def rule = conversion('B')

        when:
        def within = new ExcludedRoutes(answers, goals, limits, ctx).isWithinDepth(goal, rule)

        then:
        1 * limits.tooDeep(goal.ceiling + 1, rule) >> Optional.ofNullable(deep)
        0 * _

        expect:
        within == (deep == null)

        where:
        deep << [null, type('B')]
    }

    def 'a call has no depth limit, because its parameters are declared types'() {
        def rule = conversion('B').calling(Graphs.call(FakeElements.method('m', null)))

        when:
        def within = new ExcludedRoutes(answers, goals, limits, ctx).isWithinDepth(goal, rule)

        then:
        0 * _

        expect:
        within
    }

    def 'only the rules of the answers count'() {
        ExcludedRoutes subject = Spy(constructorArgs: [answers, goals, limits, ctx])
        def rule = conversion('B')
        def refusal = Refusal.of(Subjects.none(), 'no')
        def decline = Decline.of('a route', 'no')

        when:
        def rules = subject.rules(goal).toList()

        then:
        1 * answers.of(goal, ctx) >> Stream.of(rule, refusal, decline).map { new Answers.Given(RuleStrategy, it) }
        1 * subject.ignore(refusal) >> { callRealMethod() }
        1 * subject.ignore(decline) >> { callRealMethod() }
        1 * subject._
        0 * _

        expect:
        rules == [rule]
    }

    private static Rule conversion(final String needed) {
        Rule.of(Rule.Kind.CONVERT, needed, 1, CODE, Premise.from(type(needed)))
    }
}
