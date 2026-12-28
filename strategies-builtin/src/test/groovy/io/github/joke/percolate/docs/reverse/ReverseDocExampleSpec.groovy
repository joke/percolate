package io.github.joke.percolate.docs.reverse

import spock.lang.Specification
import spock.lang.Tag

import java.time.LocalDate

/** Backs the manual's page on {@code @Reverse}: each example mapper runs in both directions. */
@Tag('integration')
class ReverseDocExampleSpec extends Specification {

    def 'a person goes to its DTO and back'() {
        def mapper = new PersonMapperImpl()

        when:
        def dto = mapper.toDto(new Person('Ada', 'Lovelace', LocalDate.of(1815, 12, 10), new Address('London')))
        def person = mapper.fromDto(dto)

        then:
        0 * _

        expect:
        verifyAll(dto) {
            firstName() == 'Ada'
            surname() == 'Lovelace'
            birthday() == '10.12.1815'
            city() == 'London'
            kind() == 'person'
        }
        verifyAll(person) {
            firstName() == 'Ada'
            lastName() == 'Lovelace'
            born() == LocalDate.of(1815, 12, 10)
            address().city() == 'London'
        }
    }

    def 'the colour #colour becomes #color and then #back'() {
        def mapper = new ColorMapperImpl()

        expect:
        mapper.toColor(colour) == color
        mapper.fromColor(color) == back

        where:
        colour         | color      | back
        Colour.GREY    | Color.GRAY | Colour.GREY
        Colour.RED     | Color.RED  | Colour.RED
        Colour.CRIMSON | Color.RED  | Colour.RED
    }

    def 'a book goes to its label and back with a method for each direction'() {
        def mapper = new ColorMapperImpl()

        when:
        def label = mapper.toLabel(new Book('Emma'))
        def book = mapper.fromLabel(label)

        then:
        0 * _

        expect:
        label.title() == "'Emma'"
        book.name() == 'Emma'
    }
}
