package io.github.joke.percolate.spi.type

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

/** {@link Modifiability}: when a value is passed on, and when two marks agree. */
@Tag('unit')
class ModifiabilitySpec extends Specification {

    def '#source to #target passes on: #passes, agrees: #agrees'() {
        expect:
        source.passesOn(target) == passes
        source.agreesWith(target) == agrees

        where:
        source       | target       | passes | agrees
        MODIFIABLE   | MODIFIABLE   | false  | true
        MODIFIABLE   | UNMODIFIABLE | false  | false
        MODIFIABLE   | VIEW         | false  | false
        UNMODIFIABLE | MODIFIABLE   | false  | false
        UNMODIFIABLE | UNMODIFIABLE | true   | true
        UNMODIFIABLE | VIEW         | true   | true
        VIEW         | MODIFIABLE   | false  | false
        VIEW         | UNMODIFIABLE | false  | false
        VIEW         | VIEW         | false  | false
    }
}
