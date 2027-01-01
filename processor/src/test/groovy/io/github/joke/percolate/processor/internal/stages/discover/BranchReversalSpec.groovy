package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.Reversal
import io.github.joke.percolate.spi.method.ResolvedMethod
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.input

/** What the branches of the first method become in the reverse. */
@Tag('unit')
class BranchReversalSpec extends Specification {

    BranchReversal reversal = Spy()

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

    def 'each branch gives its error and its replacement, and equal errors appear one time'() {
        def one = input('b', 'one')
        def two = input('b', 'two')
        def three = input('b', 'three')
        def replaced = input('b', 'new')
        def given = reversed([one, two, three])

        when:
        reversal.reverse(given, derived)

        then:
        1 * reversal.error(given, one) >> Optional.of('lost')
        1 * reversal.error(given, two) >> Optional.of('lost')
        1 * reversal.error(given, three) >> Optional.empty()
        1 * reversal.replacement(given, one) >> Optional.empty()
        1 * reversal.replacement(given, two) >> Optional.of(replaced)
        1 * reversal.replacement(given, three) >> Optional.of(replaced)
        1 * reversal._
        0 * _

        expect:
        derived.errors == ['lost']
        derived.branches == [replaced, replaced]
    }

    def 'the error of a branch #what'() {
        def branch = input('b').withReversal(statement)

        expect:
        reversal.error(reversed([branch], [input('b')]), branch) == error

        where:
        what                 | statement                                    || error
        'that is replaced'   | Optional.of(Reversal.replacedBy(input('n'))) || Optional.empty()
        'that is dropped'    | Optional.of(Reversal.dropped())              || Optional.empty()
        'that is refused'    | Optional.of(Reversal.refused('', 'lost'))    ||
                Optional.of("a branch of 'to()' has no reverse: lost")
        'with no statement'  | Optional.empty()                             ||
                Optional.of("a branch of 'to()' has no reverse. Declare the mapping of this method itself")
    }

    def 'a replacement stands at the declaration of the reverse'() {
        def branch = input('b', 'old').withReversal(Optional.of(Reversal.replacedBy(input('b', 'new'))))

        expect:
        reversal.replacement(reversed([branch]), branch) == Optional.of(input('b', 'new').withSubject(subject))
    }

    def 'a branch that #what has no replacement'() {
        def branch = input('b').withReversal(statement)

        expect:
        reversal.replacement(reversed([branch]), branch) == Optional.empty()

        where:
        what               | statement
        'is dropped'       | Optional.of(Reversal.dropped())
        'is refused'       | Optional.of(Reversal.refused('', 'lost'))
        'states nothing'   | Optional.empty()
    }
}
