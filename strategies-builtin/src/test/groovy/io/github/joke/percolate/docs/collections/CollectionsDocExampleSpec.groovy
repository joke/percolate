package io.github.joke.percolate.docs.collections

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's collections page. {@code TeamMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing. Each method witnesses one
 * container mechanism: same-kind element conversion, cross-kind, a Stream source, and presence composed
 * inside a container.
 */
@Tag('integration')
class CollectionsDocExampleSpec extends Specification {

    TeamMapper mapper = new TeamMapperImpl()

    def 'map converts each element of the List, delegating to the element method'() {
        def team = new Team([new Member('Ada'), new Member('Grace')])

        expect:
        mapper.map(team).members*.name == ['Ada', 'Grace']
    }

    def 'toSortedTags converts a Set source into a List target'() {
        expect:
        mapper.toSortedTags(['b', 'a'] as Set).toSorted() == ['a', 'b']
    }

    def 'toUniqueTags collects a Stream source into a Set target'() {
        expect:
        mapper.toUniqueTags(['x', 'x', 'y'].stream()) == ['x', 'y'] as Set
    }

    def 'toPresentTags is handwritten and leaves out the empty elements'() {
        expect:
        mapper.toPresentTags([Optional.of('a'), Optional.empty(), Optional.of('b')]) == ['a', 'b'] as Set
    }

    def 'toAllTags puts the elements of each inner List into one Set'() {
        expect:
        mapper.toAllTags([['a', 'b'], [], ['c']]) == ['a', 'b', 'c'] as Set
    }

    def 'toRoster composes a List of Lists into an Optional Set and converts each element'() {
        def squads = [[new Member('Ada')], [], [new Member('Grace')]]

        expect:
        mapper.toRoster(squads).get()*.name.toSorted() == ['Ada', 'Grace']
    }

    def 'a container with the same content is a copy that keeps the order, and a later change has no effect on it'() {
        def titles = ['Dune', 'Emma']
        def stock = [Dune: 1, Emma: 2]
        def codes = [2, 1] as int[]
        def shelf = new Shelf(titles, ['zen', 'art', 'new'] as LinkedHashSet, stock, codes)
        ShelfMapper shelfMapper = new ShelfMapperImpl()

        when:
        def view = shelfMapper.map(shelf)
        titles << 'Ulysses'
        stock.Emma = 0
        codes[0] = 0

        then:
        0 * _

        expect:
        verifyAll(view) {
            it.titles == ['Dune', 'Emma']
            genres.toList() == ['zen', 'art', 'new']
            it.stock == [Dune: 1, Emma: 2]
            it.codes == [2, 1] as int[]
        }
    }

    def 'a method of the author shares the list with the source'() {
        def titles = ['Dune']
        SharingShelfMapper shelfMapper = new SharingShelfMapperImpl()

        when:
        def view = shelfMapper.map(new Shelf(titles, [] as Set, [:]))

        then:
        0 * _

        expect:
        view.titles.is(titles)
    }
}
