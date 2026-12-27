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

    def 'toTagGroups keeps each inner List as one inner Set'() {
        expect:
        mapper.toTagGroups([['a', 'a'], [], ['c']]) == [['a'] as Set, [] as Set, ['c'] as Set]
    }

    def 'toAllTags is handwritten and puts the elements of each inner List into one Set'() {
        expect:
        mapper.toAllTags([['a', 'b'], [], ['c']]) == ['a', 'b', 'c'] as Set
    }

    def 'toRoster converts each element of a List of Lists and wraps the result'() {
        def squads = [[new Member('Ada')], [], [new Member('Grace')]]

        expect:
        mapper.toRoster(squads).get()*.name == [['Ada'], [], ['Grace']]
    }

    def 'byNumber converts each key and each value of a Map into a sorted map'() {
        CatalogMapper catalog = new CatalogMapperImpl()

        when:
        def labels = catalog.byNumber(['10': new Product('Dune'), '9': new Product('Emma')])

        then:
        0 * _

        expect:
        labels instanceof TreeMap
        labels.keySet().toList() == [9, 10]
        labels.values()*.name == ['Emma', 'Dune']
    }

    def 'summed is handwritten and adds the counts of keys that become equal'() {
        CatalogMapper catalog = new CatalogMapperImpl()

        expect:
        catalog.toStock(new Delivery(['1': 2, '01': 3])).counts == [1: 5]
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

    def 'a marked target refuses a change, and a target without a mark accepts it'() {
        def titles = ['Dune', 'Emma']
        def sides = [['Ulysses']]
        PlaylistMapper playlists = new PlaylistMapperImpl()

        when:
        def view = playlists.map(new Playlist(titles, sides))
        titles << 'Momo'
        view.drafts << 'Draft'
        view.sides << []

        then:
        0 * _

        expect:
        view.titles == ['Dune', 'Emma']
        view.drafts == ['Dune', 'Emma', 'Draft']
        view.sides == [['Ulysses'], []]

        when:
        view.titles << 'x'

        then:
        thrown(UnsupportedOperationException)
        0 * _

        when:
        view.sides[0] << 'x'

        then:
        thrown(UnsupportedOperationException)
        0 * _
    }
}
