package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Which offered rule a goal can use.
 */
@Tag('unit')
class RuleAdmissionSpec extends Specification {

    ResolveCtx ctx = Mock()
    GoalFactory goals = Mock()
    CallRules callRules = Mock()
    ResultCheck resultCheck = Mock()
    @Subject
    RuleAdmission admission = new RuleAdmission(ctx, goals, callRules, resultCheck)

    Refusal unfit = Refusal.of(Subjects.none(), 'unfit')
    Refusal endless = Refusal.of(Subjects.none(), 'endless')

    def 'an unfit result is refused, and a call that would never end has this reason instead'() {
        def goal = key()
        def subject = rule('m')
        def loop = Refusal.of(Subjects.none(), 'loop')

        when:
        def refusal = admission.refusalOf(goal, subject)

        then:
        1 * resultCheck.refusalOf(goal, subject) >> Optional.of(unfit)
        1 * callRules.refusalOf(goal, subject) >> Optional.ofNullable(endlessCall ? loop : null)
        0 * _

        expect:
        refusal.get().is(endlessCall ? loop : unfit)

        where:
        endlessCall << [false, true]
    }

    def 'a missing ambient value comes before the call'() {
        def premise = Premise.named('n', type('A'), 'k')
        def goal = key()
        def subject = rule('m', 1, Premise.from(type('B')), premise)

        when:
        def refusal = admission.refusalOf(goal, subject)

        then:
        1 * resultCheck.refusalOf(goal, subject) >> Optional.empty()
        1 * callRules.missingInput(goal, subject, premise) >> Optional.of(unfit)
        0 * _

        expect:
        refusal == Optional.of(unfit)
    }

    def 'a rule with all inputs is refused only by the call rules'() {
        def goal = key()
        def subject = rule('m')

        when:
        def refusal = admission.refusalOf(goal, subject)

        then:
        1 * resultCheck.refusalOf(goal, subject) >> Optional.empty()
        1 * callRules.refusalOf(goal, subject) >> Optional.of(endless)
        0 * _

        expect:
        refusal == Optional.of(endless)
    }

    def 'a rule that reads #kind of a target with members #kept'() {
        def goal = key(binding: binding(members: [name: binding()]))

        expect:
        admission.keepsMembers(goal, rule('r', 1, premises as Premise[])) == keeps

        where:
        kind           | premises                                                          || keeps
        'the source'   | [Premise.source(type('A'))]                                       || false
        'each element' | [Premise.each(type('A'), type('B'))]                              || false
        'the content'  | [Premise.present(type('A'), type('B')), Premise.source(type('A'))] || true
        'a member'     | [Premise.member('name', type('A'))]                               || true
        kept = keeps ? 'is kept' : 'is not used'
    }

    def 'a target without members keeps any rule'() {
        expect:
        admission.keepsMembers(key(), rule('r', 1, Premise.source(type('A'))))
    }

    def 'a conversion with members does not drop a source that already has the target type'() {
        def goal = key(binding: binding(members: [name: binding()]))
        def subject = rule('r', 1, Premise.from(type('A')))

        when:
        def drops = admission.dropsSource(goal, subject)

        then:
        1 * goals.passes(goal, goal.target()) >> passes
        0 * _

        expect:
        drops == passes

        where:
        passes << [true, false]
    }

    def 'a rule without a source premise or members drops nothing'() {
        def goal = key(binding: binding(members: members))

        when:
        def drops = admission.dropsSource(goal, rule('r', 1, premises as Premise[]))

        then:
        calls * goals.passes(goal, goal.target()) >> true
        0 * _

        expect:
        !drops

        where:
        members        | premises                           | calls
        [:]            | [Premise.from(type('A'))]          | 0
        [name: binding()] | [Premise.member('name', type('A'))] | 1
    }

    def 'the members of a nullable target wait for a present source'() {
        def goal = key(target: target, source: source)
        def subject = rule('r', 1, premise)

        when:
        def waits = admission.waitsForContent(goal, subject)

        then:
        asked * ctx.isOptional(source.type) >> false
        0 * _

        expect:
        waits == expected

        where:
        target             | source             | premise                          | asked || expected
        nullable('T')      | nullable('S')      | Premise.member('m', type('A'))   | 0     || true
        nullable('T')      | type('S')          | Premise.member('m', type('A'))   | 1     || false
        nullable('T')      | nullable('S')      | Premise.from(type('A'))          | 0     || false
        type('T')          | nullable('S')      | Premise.member('m', type('A'))   | 0     || false
    }

    def 'a source premise needs a source that passes'() {
        def goal = key(source: type('A'))
        def premise = Premise.source(type('A'))

        when:
        def possible = admission.isPossible(goal, premise)

        then:
        1 * goals.passes(goal, type('A')) >> false
        0 * _

        expect:
        !possible
    }

    def 'a from premise must not lead back to the same goal unless the source passes'() {
        def goal = key(target: type('T'))
        def premise = Premise.from(premiseType)

        when:
        def useful = admission.isPossible(goal, premise)

        then:
        1 * goals.isPassed(goal, premise) >> passed
        0 * _

        expect:
        useful == expected

        where:
        premiseType | passed || expected
        type('T')   | false  || false
        type('T')   | true   || true
        type('U')   | false  || true
    }

    def 'a member premise needs a declaration, and other premises need none'() {
        def goal = key(binding: binding(members: [name: binding()]))

        when:
        def results = [
            admission.isPossible(goal, Premise.member('name', type('A'))),
            admission.isPossible(goal, Premise.member('other', type('A'))),
            admission.isPossible(goal, Premise.named('n', type('A'), 'k')),
        ]

        then:
        0 * _

        expect:
        results == [true, false, true]
    }

    def 'a rule applies only if each check permits it'() {
        def goal = key()
        def premise = Premise.source(type('A'))

        when:
        def applies = admission.applies(goal, rule('r', 1, premise))

        then:
        1 * goals.passes(goal, type('A')) >> passes
        0 * _

        expect:
        applies == passes

        where:
        passes << [true, false]
    }
}
