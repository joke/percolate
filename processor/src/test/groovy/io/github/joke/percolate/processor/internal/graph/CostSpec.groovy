package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class CostSpec extends Specification {

    def 'totality dominates weight in the lexicographic order'() {
        when: 'fewer partials wins despite a higher weight; equal partials fall to weight'
        def fewerPartialsWins = Cost.finite(0, 100.0) < Cost.finite(1, 1.0)
        def weightBreaksTie = Cost.finite(1, 1.0) < Cost.finite(1, 2.0)

        then:
        0 * _

        expect:
        fewerPartialsWins
        weightBreaksTie
    }

    def 'INFINITE is greater than every finite cost and equal to itself'() {
        when:
        def finiteBelowInfinite = Cost.finite(9, 9.0) < Cost.INFINITE
        def zeroBelowInfinite = Cost.ZERO < Cost.INFINITE
        def infiniteEqualsItself = Cost.INFINITE <=> Cost.INFINITE

        then:
        0 * _

        expect:
        finiteBelowInfinite
        zeroBelowInfinite
        infiniteEqualsItself == 0
    }

    def 'reachability is finiteness'() {
        when:
        def zeroReachable = Cost.ZERO.reachable
        def finiteReachable = Cost.finite(3, 4.0).reachable
        def infiniteReachable = Cost.INFINITE.reachable

        then:
        0 * _

        expect:
        zeroReachable
        finiteReachable
        !infiniteReachable
    }

    def 'plus adds componentwise and is absorbed by INFINITE'() {
        when:
        def componentwise = Cost.finite(1, 2.0) + Cost.finite(2, 3.0)
        def absorbedRight = Cost.finite(1, 2.0) + Cost.INFINITE
        def absorbedLeft = Cost.INFINITE + Cost.ZERO
        def zeroIdentity = Cost.ZERO + Cost.finite(1, 1.0)

        then:
        0 * _

        expect:
        componentwise == Cost.finite(3, 5.0)
        absorbedRight == Cost.INFINITE
        absorbedLeft == Cost.INFINITE
        zeroIdentity == Cost.finite(1, 1.0)
    }

    def 'min picks the cheaper cost'() {
        when:
        def cheaperFinite = Cost.finite(0, 5.0).min(Cost.finite(1, 1.0))
        def cheaperThanInfinite = Cost.finite(2, 2.0).min(Cost.INFINITE)

        then:
        0 * _

        expect:
        cheaperFinite == Cost.finite(0, 5.0)
        cheaperThanInfinite == Cost.finite(2, 2.0)
    }

    def 'toString names the components of a finite cost'() {
        when:
        def text = Cost.finite(2, 1.5d).toString()

        then:
        0 * _

        expect:
        text.contains('partials=2')
        text.contains('weight=1.5')
    }

    def 'costs with equal components are equal and hash alike'() {
        when:
        def first = Cost.finite(2, 1.5d)
        def second = Cost.finite(2, 1.5d)

        then:
        0 * _

        expect:
        first == second
        first.hashCode() == second.hashCode()
        first != Cost.INFINITE
    }

    def 'the infinite flag is set only on the unreachable cost'() {
        when:
        def infiniteFlag = Cost.INFINITE.infinite
        def finiteFlag = Cost.ZERO.infinite

        then:
        0 * _

        expect:
        infiniteFlag
        !finiteFlag
    }

    def 'compareTo orders infinite and finite costs in both directions'() {
        when: 'an infinite receiver is greater; an infinite argument is smaller'
        def infiniteReceiver = Cost.INFINITE <=> Cost.finite(0, 0.0)
        def infiniteArgument = Cost.finite(0, 0.0) <=> Cost.INFINITE

        and: 'finite costs order by partials first (both directions)'
        def partialsForward = Cost.finite(0, 9.0) <=> Cost.finite(1, 1.0)
        def partialsBackward = Cost.finite(1, 1.0) <=> Cost.finite(0, 9.0)

        and: 'equal partials fall through to the weight tie-break (both directions)'
        def weightForward = Cost.finite(1, 2.0) <=> Cost.finite(1, 3.0)
        def weightBackward = Cost.finite(1, 3.0) <=> Cost.finite(1, 2.0)
        def weightEqual = Cost.finite(1, 2.0) <=> Cost.finite(1, 2.0)

        then:
        0 * _

        expect:
        infiniteReceiver > 0
        infiniteArgument < 0
        partialsForward < 0
        partialsBackward > 0
        weightForward < 0
        weightBackward > 0
        weightEqual == 0
    }
}
