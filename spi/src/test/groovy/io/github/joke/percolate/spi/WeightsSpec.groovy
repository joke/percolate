package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class WeightsSpec extends Specification {

    def 'CONTAINER weight equals 2'() {
        when:
        def container = Weights.CONTAINER

        then:
        0 * _

        expect:
        container == 2
    }

    def 'CONTAINER weight is greater than STEP and less than EXPENSIVE'() {
        when:
        def container = Weights.CONTAINER

        then:
        0 * _

        expect:
        Weights.STEP < container
        container < Weights.EXPENSIVE
    }

    def 'STEP and METHOD are the cheapest non-NOOP weights'() {
        when:
        def step = Weights.STEP
        def method = Weights.METHOD
        def noop = Weights.NOOP

        then:
        0 * _

        expect:
        step == 1
        method == 1
        noop == 0
    }

    def 'path-segment access weights encode getter < method < field precedence'() {
        when:
        def getter = Weights.STEP_GETTER
        def method = Weights.STEP_METHOD
        def field = Weights.STEP_FIELD

        then:
        0 * _

        expect:
        getter == 1
        method == 2
        field == 3
        getter < method
        method < field
    }
}
