package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.BiPredicate

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The arguments of a call that the parameters of the mapper method give by their names.
 */
@Tag('unit')
class ArgumentsSpec extends Specification {

    CallRules callRules = Mock()

    @Subject
    Arguments arguments = new Arguments(callRules)

    def goal = key(inputs: inputs(input('a', nullable('A')), input('b', type('B'))))

    static Structure.Offer offer(final Premise... premises) {
        new Structure.Offer(Specification, Rule.of(Rule.Kind.CALL, 'call', 1, CODE, premises))
    }

    def 'a call is a candidate if each of its names can be used'() {
        def a = Premise.input('a', type('A'))
        def other = Premise.input('x', type('X'))
        def good = offer(a, Premise.named('n', type('N'), 'k'))
        def bad = offer(other)

        when:
        def found = arguments.candidates(goal, [good, bad])

        then:
        1 * callRules.missingArgument(goal, good.rule, a) >> Optional.empty()
        1 * callRules.missingArgument(goal, bad.rule, other) >> Optional.of(Refusal.of(Subjects.none(), 'no'))
        0 * _

        expect:
        found == [good]
    }

    def 'candidates are mixed if their names differ: #expected'() {
        expect:
        arguments.isMixed([offer(Premise.input('a', type('A'))), offer(Premise.input(name, type('A')))]) == expected

        where:
        name | expected
        'a'  | false
        'b'  | true
    }

    def 'no candidate is not mixed'() {
        expect:
        !arguments.isMixed([])
    }

    def 'each parameter has to take its argument: #accepted'() {
        BiPredicate takes = Mock()
        def call = offer(Premise.input('a', type('P')), Premise.input('b', type('Q')))

        when:
        def result = arguments.takes(goal, call, takes)

        then:
        1 * takes.test(type('A'), type('P')) >> true
        1 * takes.test(type('B'), type('Q')) >> accepted
        0 * _

        expect:
        result == accepted

        where:
        accepted << [true, false]
    }

    def 'the argument is the parameter with the name, whatever its nullness'() {
        expect:
        arguments.argument(goal, Premise.input('a', type('P'))) == type('A')
    }

    def 'the signature has the parameters by name only'() {
        def parameter = type('P')
        def call = offer(Premise.input('a', parameter), Premise.named('n', type('N'), 'k'))

        expect:
        arguments.signature(call) == [a: parameter.type]
    }
}
