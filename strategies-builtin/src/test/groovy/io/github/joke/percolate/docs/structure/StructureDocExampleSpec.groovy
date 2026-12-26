package io.github.joke.percolate.docs.structure

import java.time.LocalDate
import java.time.OffsetDateTime
import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page on how the types decide a mapping, and the replacements of the migration page. Both mappers
 * are real source compiled by the ordinary {@code compileTestJava} task.
 */
@Tag('integration')
class StructureDocExampleSpec extends Specification {

    StructureMapper mapper = new StructureMapperImpl()

    def 'a target with declared parts is built, with the methods for exactly the pairs of its parts'() {
        def shelf = new Shelf([new Code('a'), new Code('b')], [[new Code('c')], [], [new Code('d')]])

        when:
        def summary = mapper.summary(shelf)

        then:
        0 * _

        expect:
        summary.first.text == 'a'
        summary.all*.text.toSorted() == ['c', 'd']
    }

    def 'a list of the same type is a copy'() {
        def names = ['a']

        when:
        def copy = mapper.names(names)

        then:
        0 * _

        expect:
        copy == names
        !copy.is(names)
    }

    def 'an absent value stays absent'() {
        expect:
        !mapper.maybe(null).present
        mapper.maybe(new Code('a')).get().text == 'a'
    }

    def 'a value feeds its supertype, and a method takes a subtype'() {
        def code = new Code('a')

        expect:
        mapper.any(code).is(code)
        mapper.isbn(new Isbn('b')).text == 'b'
    }

    def 'sequences are mapped element by element, and one value is wrapped'() {
        expect:
        mapper.labels([new Code('a')] as Set)*.text == ['a']
        mapper.listOfOne(new Code('b'))*.text == ['b']
    }

    def 'two plain values take a chain of conversions'() {
        expect:
        mapper.count(3) == 3L
    }

    def 'the replacement methods give the result for a null list and for a date'() {
        ReplacementMapper replacements = new ReplacementMapperImpl()

        when:
        def post = replacements.map(new Draft(null, OffsetDateTime.parse('2020-01-02T03:04:05Z')))

        then:
        0 * _

        expect:
        post.lengths == []
        post.day == LocalDate.of(2020, 1, 2)
    }
}
