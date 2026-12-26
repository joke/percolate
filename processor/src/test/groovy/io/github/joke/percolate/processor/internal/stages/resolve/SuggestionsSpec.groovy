package io.github.joke.percolate.processor.internal.stages.resolve

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

/** The names that exist, and the one that the author probably meant. */
@Tag('unit')
class SuggestionsSpec extends Specification {

    @Subject
    Suggestions suggestions = new Suggestions()

    def 'the similar name of #name among #candidates is #expected'() {
        expect:
        suggestions.similar(name, candidates) == Optional.ofNullable(expected)

        where:
        name    | candidates              || expected
        'NAME'  | ['nane', 'name']        | 'name'
        'nmae'  | ['age', 'name']         | 'name'
        'nam'   | ['names', 'name']       | 'name'
        'nme'   | ['nameXyz', 'name']     | 'name'
        'zip'   | ['name']                | null
        'ab'    | ['cd']                  | null
    }

    def 'the distance from #from to #to is #expected'() {
        expect:
        suggestions.distance(from, to) == expected

        where:
        from     | to       || expected
        ''       | 'ab'     | 2
        'ab'     | ''       | 2
        'abc'    | 'abc'    | 0
        'abc'    | 'axc'    | 1
        'abc'    | 'ab'     | 1
        'ab'     | 'abc'    | 1
        'ab'     | 'ba'     | 1
        'abcd'   | 'acbd'   | 1
        'kitten' | 'sitting'| 3
    }

    def 'two characters are swapped only if both stand in the other order'() {
        expect:
        suggestions.isSwap(from, to, i, j) == expected

        where:
        from | to   | i | j || expected
        'ab' | 'ba' | 2 | 2 | true
        'ab' | 'bx' | 2 | 2 | false
        'ab' | 'xa' | 2 | 2 | false
        'ab' | 'ba' | 1 | 2 | false
        'ab' | 'ba' | 2 | 1 | false
    }

    def 'a proposal has the path before the name, and there is none without a similar name'() {
        expect:
        suggestions.proposal('a.', 'nmae', ['name']) == " Did you mean 'a.name'?"
        suggestions.proposal('a.', 'zip', ['name']) == ''
    }

    def 'the properties of a type are listed'() {
        expect:
        suggestions.properties('Person', []) == 'Person has no property.'
        suggestions.properties('Person', ['name', 'age']) == 'Person has the properties name, age.'
    }
}
