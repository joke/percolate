package io.github.joke.percolate.docs.construction

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page about building the target. The mappers are real source, compiled by the ordinary
 * {@code compileTestJava} task.
 */
@Tag('integration')
class ConstructionDocExampleSpec extends Specification {

    def mapper = new ConstructionMapperImpl()

    def 'a record is built with its canonical constructor'() {
        def summary = mapper.toSummary(new PersonDto('Ada', 36))

        expect:
        summary.name() == 'Ada'
        summary.age() == 36
    }

    def 'a class with one constructor gets the other properties from its setters'() {
        def ticket = mapper.toTicket(new PersonDto('Ada', 36))

        expect:
        ticket.id == 'Ada'
        ticket.age == 36
    }

    def 'a property named in @Ignore keeps the default of the class'() {
        def profile = mapper.toProfile(new PersonDto('Ada', 36))

        expect:
        profile.name == 'Ada'
        profile.nickname == 'none'
    }

    def 'a method of your own creates a class that percolate cannot create'() {
        def temperature = new FactoryMapperImpl().toTemperature(new ReadingDto(21.5d))

        expect:
        temperature.degrees == 21.5d
        temperature.unit == 'C'
    }

    def 'the first example of the manual maps a person'() {
        expect:
        new TasteMapperImpl().map(new PersonDto('Ada', 36)) == new Summary('Ada', 36)
    }
}
