package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.conversion.Place
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Which offered rule a goal can use.
 */
@Tag('unit')
class RuleAdmissionSpec extends Specification {

    GoalFactory goals = Mock()
    CallRules callRules = Mock()
    ResultCheck resultCheck = Mock()
    @Subject
    ArgumentRefusals argumentRefusals = Mock()
    RuleAdmission admission = new RuleAdmission(goals, callRules, resultCheck, argumentRefusals)

    Refusal unfit = Refusal.of(Subjects.none(), 'unfit')
    Refusal endless = Refusal.of(Subjects.none(), 'endless')

    def 'an unfit result is refused before a missing ambient value'() {
        def goal = key()
        def subject = rule('m', 1, Premise.named('n', type('A'), 'k'))

        when:
        def refusal = admission.refusalOf(goal, subject)

        then:
        1 * resultCheck.refusalOf(goal, subject) >> Optional.of(unfit)
        0 * _

        expect:
        refusal == Optional.of(unfit)
    }

    def 'a rule with a fit result is refused if an ambient value is missing'() {
        def premise = Premise.named('n', type('A'), 'k')
        def goal = key()
        def subject = rule('m', 1, Premise.from(type('B')), premise)

        when:
        def refusal = admission.refusalOf(goal, subject)

        then:
        1 * resultCheck.refusalOf(goal, subject) >> Optional.empty()
        1 * callRules.missingInput(goal, subject, premise) >> Optional.ofNullable(found)
        0 * _

        expect:
        refusal == Optional.ofNullable(found)

        where:
        found << [null, Refusal.of(Subjects.none(), 'missing')]
    }

    def 'a source premise needs a source that Java accepts there'() {
        def goal = key(source: type('A'))
        def premise = Premise.source(type('A'))

        when:
        def possible = admission.isPossible(goal, rule('r', 1, premise), premise)

        then:
        1 * goals.accepts(goal, type('A')) >> accepted
        0 * _

        expect:
        possible == accepted

        where:
        accepted << [true, false]
    }

    def 'a from premise must not lead back to the same goal unless the source passes'() {
        def goal = key(target: type('T'))
        def premise = Premise.from(premiseType)
        def subject = rule('r', 1, premise)

        when:
        def useful = admission.isPossible(goal, subject, premise)

        then:
        1 * goals.isPassed(goal, subject, premise) >> passed
        0 * _

        expect:
        useful == expected

        where:
        premiseType | passed | expected
        type('T')   | false  | false
        type('T')   | true   | true
        type('U')   | false  | true
    }

    def 'a member premise needs a declaration, and other premises need none'() {
        def goal = key(binding: binding(members: [name: binding()]))
        def subject = rule('r')

        when:
        def results = [
                admission.isPossible(goal, subject, Premise.member('name', type('A'))),
                admission.isPossible(goal, subject, Premise.member('other', type('A'))),
                admission.isPossible(goal, subject, Premise.named('n', type('A'), 'k')),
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
        1 * goals.accepts(goal, type('A')) >> passes
        0 * _

        expect:
        applies == passes

        where:
        passes << [true, false]
    }

    def 'a rule is a call of the named method if the goal names one and the rule is a call: #using, #kind'() {
        def goal = key(binding: binding().withUsing(Optional.ofNullable(using)))

        expect:
        admission.isNamedCall(goal, Rule.of(kind, 'm', 1, CODE)) == named

        where:
        using  | kind              | named
        'conv' | Rule.Kind.CALL    | true
        'conv' | Rule.Kind.CONVERT | false
        null   | Rule.Kind.CALL    | false
    }

    def 'the result of a named call does not have to fit'() {
        def goal = key(binding: binding().withUsing(Optional.of('conv')))
        def call = Rule.of(Rule.Kind.CALL, 'm', 1, CODE)

        when:
        def refusal = admission.refusalOf(goal, call)

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'a premise for a source without a branch needs a declaration, and else says what the strategy wrote'() {
        def premise = Premise.otherwise(type('T'), 'declare one')

        when:
        def refusal = admission.undeclared(key(binding: declared), rule('b', 1, premise))

        then:
        0 * _

        expect:
        refusal*.reason*.apply(null) == text

        where:
        declared                                       || text
        binding()                                      | [Optional.of('declare one')]
        binding(path: ['a'], bound: true)              | []
        binding(members: [x: binding()])               | []
        binding(ignored: ['x'])                          | []
        binding().withUsing(Optional.of('m'))          | []
    }

    def 'a rule without a premise for other values needs no declaration'() {
        expect:
        admission.undeclared(key(), rule('b', 1, Premise.source(type('T')))).empty
    }

    def 'a parameter by name is possible and asked for where the goal has named arguments: #named'() {
        def premise = Premise.input('settings', type('A'))
        def goal = key(binding: binding(bound: named).withUsing(named ? Optional.of('f') : Optional.empty()))
        def subject = rule('r', 1, premise)

        when:
        def refusal = admission.missingInput(goal, subject)
        def possible = admission.isPossible(goal, subject, premise)

        then:
        (named ? 1 : 0) * argumentRefusals.refusalOf(goal, subject) >> Optional.empty()
        0 * _

        expect:
        refusal.empty
        possible == named

        where:
        named << [true, false]
    }

    def 'the refusal of a method that excluded a conversion also names @OnlyByName: #advice'() {
        def refusal = advice.empty
                ? Refusal.of(Subjects.none(), 'no')
                : Refusal.of(Subjects.none(), 'no').correcting(advice)
        Place place = Mock()

        when:
        def hinted = admission.hinted(rule('find(…)'), refusal)
        def correction = hinted.correction.apply(place)

        then:
        0 * _

        expect:
        correction == Optional.of(expected)

        where:
        advice    | expected
        'Do this' | "Do this. Or put @OnlyByName on 'find(…)', so that percolate does not select it by its types"
        ''        | "Percolate selected it by its types: put @OnlyByName on 'find(…)', so that percolate does not select it by its types"
    }
}
