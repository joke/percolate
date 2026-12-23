package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class WeightsSpec extends Specification {

    def 'CONTAINER weight equals two steps'() {
        when:
        def container = Weights.CONTAINER

        then:
        0 * _

        expect:
        container == 2 * Weights.STEP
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

    def 'METHOD costs one TIE_BREAK less than STEP, and NOOP costs nothing'() {
        when:
        def step = Weights.STEP
        def method = Weights.METHOD
        def noop = Weights.NOOP

        then:
        0 * _

        expect:
        step == 1000
        method == step - Weights.TIE_BREAK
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
        getter == Weights.STEP
        method == 2 * Weights.STEP
        field == 3 * Weights.STEP
        getter < method
        method < field
    }

    def 'many tie breaks together never outweigh one STEP'() {
        when:
        def tieBreak = Weights.TIE_BREAK

        then:
        0 * _

        expect:
        tieBreak > 0
        50 * tieBreak < Weights.STEP
    }
}
