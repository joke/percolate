package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.directive.Reversal
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.input

/** What the options of a target become in the reverse. */
@Tag('unit')
class InputReversalSpec extends Specification {

    InputReversal reversal = new InputReversal(new TargetPaths())

    Subject subject = Mock()
    ExecutableElement element = Stub()
    Name name = Stub()
    ResolvedMethod method = new ResolvedMethod(element, null, [], [])
    Derived derived = new Derived()

    def setup() {
        element.simpleName >> name
        name.toString() >> 'to'
    }

    Reversed reversed(Map first, Map own = [:]) {
        new Reversed(directives(method, first), directives(method, own), 'p', 'dto', [] as Set, subject)
    }

    def 'the options of a target are its own and those of its argument that it does not have'() {
        def format = input('format')
        def copy = input('format')
        def only = input('zone')

        expect:
        reversal.of(directives(method, [inputs: [a: [format], ("a.${Goal.ARGUMENT}".toString()): [copy, only]]]), ['a']) ==
                [format, only]
    }

    def 'a replacement goes to the derived target, at the place of the reverse'() {
        def given = input('format', 'old').withReversal(Optional.of(Reversal.replacedBy(input('format', 'new'))))

        when:
        reversal.reverse(reversed([inputs: [a: [given]]]), ['a'], ['b'], derived)

        then:
        0 * _

        expect:
        derived.inputs == [new DerivedInput('b', input('format', 'new').withSubject(subject))]
        derived.errors == []
    }

    def 'a dropped option gives nothing'() {
        def given = input('defaultValue').withReversal(Optional.of(Reversal.dropped()))

        when:
        reversal.reverse(reversed([inputs: [a: [given]]]), ['a'], ['b'], derived)

        then:
        0 * _

        expect:
        derived.inputs == []
        derived.errors == []
    }

    def 'a refused option is an error with its reason'() {
        def given = input('format').withReversal(Optional.of(Reversal.refused('', 'lost')))

        when:
        reversal.reverse(reversed([inputs: [a: [given]]]), ['a'], ['b'], derived)

        then:
        0 * _

        expect:
        derived.errors == ["the option 'format' of 'to()' has no reverse: lost"]
    }

    def 'an option without a statement is an error that asks for an own declaration of #asked'() {
        when:
        reversal.reverse(reversed([inputs: [a: [input('k').withSlot(slot)]]]), ['a'], target, derived)

        then:
        0 * _

        expect:
        derived.errors == ["the option 'k' of 'to()' has no reverse. Add an own declaration for ${asked} to this method"
                                   .toString()]

        where:
        slot | target | asked
        ''   | ['b']  | "'b'"
        'X'  | []     | "'X'"
        ''   | []     | 'the return value'
    }

    def 'an own option wins over #what'() {
        def own = [inputs: [b: [input('format', 'own')]]]

        when:
        reversal.reverse(reversed([inputs: [a: [given]]], own), ['a'], ['b'], derived)

        then:
        0 * _

        expect:
        derived.inputs == []
        derived.errors == []

        where:
        what                  | given
        'a replacement'       | input('format').withReversal(Optional.of(Reversal.replacedBy(input('format'))))
        'a refusal'           | input('format').withReversal(Optional.of(Reversal.refused('', 'lost')))
        'a missing statement' | input('format')
    }

    def 'an own option of a different slot does not win'() {
        def given = input('k').withSlot('X')

        expect:
        !reversal.isOwn(reversed([:], [inputs: [b: [input('k').withSlot('Y')]]]), ['b'], 'k', 'X')
        reversal.isOwn(reversed([:], [inputs: [b: [given]]]), ['b'], 'k', 'X')
        !reversal.isSame(given, 'other', 'X')
    }

    def 'two derived options for one slot are an error'() {
        ['X', 'X', 'Y'].each { derived.inputs << new DerivedInput('', input('k').withSlot(it)) }
        2.times { derived.inputs << new DerivedInput('a.b', input('z')) }

        when:
        reversal.refuseRepeated(reversed([:]), derived)

        then:
        0 * _

        expect:
        derived.errors == [
                "two options 'k' of 'to()' give 'X' in this direction. Add an own 'k' for 'X' to this method",
                "two options 'z' of 'to()' give 'a.b' in this direction. Add an own 'z' for 'a.b' to this method"]
    }
}
