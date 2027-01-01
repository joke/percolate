package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Why a call cannot get its arguments by name.
 */
@Tag('unit')
class ArgumentRefusalsSpec extends Specification {

    CallRules callRules = Mock()
    ParameterNames names = Mock()
    Suggestions suggestions = Mock()

    @Subject
    ArgumentRefusals refusals = new ArgumentRefusals(callRules, names, suggestions)

    def goal = key(inputs: inputs(input('settings', type('S'))))

    static String text(final Refusal refusal) {
        refusal.reason.apply(null).get()
    }

    static Optional<String> advice(final Refusal refusal) {
        refusal.correction.apply(null)
    }

    def 'a rule that asks for no parameter is not refused, also in a method with unknown names'() {
        def unnamed = key(inputs: inputs(input('arg0', type('A')).withUnnamed(Optional.of('no names'))))

        expect:
        refusals.refusalOf(unnamed, rule('m', 1, Premise.from(type('A')))).empty
    }

    def 'unknown names come before missing ones: #unknown'() {
        ArgumentRefusals spied = Spy(constructorArgs: [callRules, names, suggestions])
        def subject = rule('m', 1, Premise.input('a', type('A')))
        def refusal = Refusal.of(Subjects.none(), 'no')

        when:
        def result = spied.refusalOf(goal, subject)

        then:
        1 * spied.asked(subject) >> ['a']
        1 * spied.unnamed(goal, subject, ['a']) >> Optional.ofNullable(unknown ? refusal : null)
        (unknown ? 0 : 1) * spied.missing(goal, subject, ['a']) >> Optional.of(refusal)
        1 * spied._
        0 * _

        expect:
        result == Optional.of(refusal)

        where:
        unknown << [true, false]
    }

    def 'the names that a rule asks for are those of its premises by name'() {
        expect:
        refusals.asked(rule('m', 1, Premise.input('a', type('A')), Premise.named('n', type('N'), 'k'))) == ['a']
    }

    def 'unknown names of the mapper method never connect, and one argument can have a source: #asked'() {
        def unnamed = key(inputs: inputs(input('arg0', type('A')).withUnnamed(Optional.of('no names'))))
        def subject = rule('m')

        when:
        def refusal = refusals.unnamed(unnamed, subject, asked).get()

        then:
        1 * callRules.suffix(subject) >> ''
        0 * _

        expect:
        text(refusal) == 'no names'
        advice(refusal) == proposed
        refusal.subject == Subjects.none()

        where:
        asked      | proposed
        ['a']      | Optional.of('Declare a source in @Map')
        ['a', 'b'] | Optional.empty()
    }

    def 'unknown names of the called method are reported for it'() {
        def called = call(method('conv', type('R').type))
        def subject = rule('m').calling(called)

        when:
        def refusal = refusals.unnamed(goal, subject, ['a']).get()

        then:
        1 * names.unknown(called.method.method) >> Optional.of('none here')
        1 * callRules.suffix(subject) >> ' (x)'
        0 * _

        expect:
        text(refusal) == 'none here (x)'
    }

    def 'known names are not refused'() {
        expect:
        refusals.unnamed(goal, rule('m'), ['a']).empty
    }

    def 'each name that the mapper method lacks is in one refusal'() {
        ArgumentRefusals spied = Spy(constructorArgs: [callRules, names, suggestions])
        def subject = rule('m')

        when:
        def refusal = spied.missing(goal, subject, ['settings', 'a', 'b']).get()

        then:
        1 * spied.method(subject) >> 'label()'
        1 * spied.quoted(['a', 'b']) >> 'A'
        1 * spied.quoted(['settings']) >> 'S'
        1 * callRules.suffix(subject) >> ''
        1 * spied.advice(goal.inputs, subject, ['settings', 'a', 'b'], ['a', 'b'], ['settings']) >> 'do'
        1 * spied._
        0 * _

        expect:
        text(refusal) == "no parameter of the mapper method has the name A of a parameter of 'label()'. " +
                'The mapper method has S'
        advice(refusal) == Optional.of('do')
        refusal.subject == Subjects.none()
    }

    def 'all names of the mapper method are not refused'() {
        expect:
        refusals.missing(goal, rule('m'), ['settings']).empty
    }

    def 'a similar name is proposed first'() {
        when:
        def result = refusals.advice(goal.inputs, rule('m'), ['setings', 'x'], ['setings', 'x'], ['settings'])

        then:
        1 * suggestions.similar('setings', ['settings']) >> Optional.of('settings')
        1 * suggestions.similar('x', ['settings']) >> Optional.empty()
        0 * _

        expect:
        result == "Rename the parameter 'setings' to 'settings'"
    }

    def 'without a similar name, one argument can have a source: #asked'() {
        when:
        def result = refusals.advice(goal.inputs, rule('label'), asked, ['p'], ['settings'])

        then:
        1 * suggestions.similar('p', ['settings']) >> Optional.empty()
        0 * _

        expect:
        result == expected

        where:
        asked      | expected
        ['p']      | 'Declare source = "settings" in @Map'
        ['p', 'q'] | "Give each parameter of 'label' the name of a parameter of the mapper method"
    }

    def 'the only mapped parameter is the proposed source: #cause'() {
        expect:
        refusals.declareSource(inputs(given as io.github.joke.percolate.processor.internal.graph.Input[])) == expected

        where:
        cause           | given                                                                      | expected
        'one'           | [input('a', type('A'))]                                                    | 'Declare source = "a" in @Map'
        'two'           | [input('a', type('A')), input('b', type('B'))]                             | 'Declare a source in @Map'
        'unknown names' | [input('arg0', type('A')).withUnnamed(Optional.of('no names'))]            | 'Declare a source in @Map'
    }

    def 'the method is named by its signature, else by the rule'() {
        expect:
        refusals.method(rule('m')) == 'm'
        refusals.method(rule('m').calling(call(method('conv', type('R').type)))) == 'conv()'
    }

    def 'names are quoted'() {
        expect:
        refusals.quoted(['a', 'b']) == "'a' and 'b'"
    }
}
