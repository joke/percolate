package com.example.smoke

import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import spock.lang.Specification
import spock.lang.Tag

@Tag('integration')
class PeopleMapperSmokeSpec extends Specification {

    def 'maps a Mono and reads a Flux'() {
        def mapper = new PeopleMapperImpl()

        expect:
        mapper.later(Mono.just(new Person('Alice', 30))).block().firstName == 'Alice'
        mapper.all(Flux.just(new Person('Bob', 40)))*.age == [40]
    }
}
