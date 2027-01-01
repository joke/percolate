package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.spi.directive.Reversal
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.input

/** What the branches of the first method become in the reverse. */
@Tag('unit')
class BranchReversalSpec extends Specification {

    BranchReversal reversal = new BranchReversal()

    Subject subject = Mock()
    ExecutableElement element = Stub()
    Name name = Stub()
    ResolvedMethod method = new ResolvedMethod(element, null, [], [])
    Derived derived = new Derived()

    def setup() {
        element.simpleName >> name
        name.toString() >> 'to'
    }

    Reversed reversed(List branches, List own = []) {
        new Reversed(directives(method, [branches: branches]), directives(method, [branches: own]), 'p', 'dto',
                [] as Set, subject)
    }

    def 'a replacement is a branch of the reverse, at the place of the reverse'() {
        def given = input('b', 'old').withReversal(Optional.of(Reversal.replacedBy(input('b', 'new'))))

        when:
        reversal.reverse(reversed([given]), derived)

        then:
        0 * _

        expect:
        derived.branches == [input('b', 'new').withSubject(subject)]
        derived.errors == []
    }

    def 'a dropped branch gives nothing'() {
        def given = input('b').withReversal(Optional.of(Reversal.dropped()))

        when:
        reversal.reverse(reversed([given]), derived)

        then:
        0 * _

        expect:
        derived.branches == []
        derived.errors == []
    }

    def 'a refused branch is an error with its reason'() {
        def given = input('b').withReversal(Optional.of(Reversal.refused('', 'lost')))

        when:
        reversal.reverse(reversed([given]), derived)

        then:
        0 * _

        expect:
        derived.branches == []
        derived.errors == ["a branch of 'to()' has no reverse: lost"]
    }

    def 'a branch without a statement is an error, also with an own branch'() {
        when:
        reversal.reverse(reversed([input('b')], [input('b')]), derived)

        then:
        0 * _

        expect:
        derived.branches == []
        derived.errors == ["a branch of 'to()' has no reverse. Declare the mapping of this method itself"]
    }

    def 'equal errors appear one time, and each replacement stays'() {
        def refused = input('b').withReversal(Optional.of(Reversal.refused('', 'lost')))
        def replaced = input('b').withReversal(Optional.of(Reversal.replacedBy(input('b', 'new'))))

        when:
        reversal.reverse(reversed([refused, replaced, input('b'), refused, replaced, input('b')]), derived)

        then:
        0 * _

        expect:
        derived.branches == [input('b', 'new').withSubject(subject)] * 2
        derived.errors == [
                "a branch of 'to()' has no reverse: lost",
                "a branch of 'to()' has no reverse. Declare the mapping of this method itself"]
    }
}
