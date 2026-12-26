package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class WeightsSpec extends Specification {

    def 'one step costs 1000, and NOOP costs nothing'() {
        when:
        def step = Weights.STEP
        def noop = Weights.NOOP

        then:
        0 * _

        expect:
        step == 1000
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

    def 'the last resort costs thirty steps'() {
        when:
        def lastResort = Weights.LAST_RESORT

        then:
        0 * _

        expect:
        lastResort == 30 * Weights.STEP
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
