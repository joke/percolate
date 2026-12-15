package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class LocationSpec extends Specification {

    def 'child places the new segment one level below the dotted parent path'() {
        when:
        def location = Location.child('address.geo', 'lat')

        then:
        0 * _

        expect:
        location instanceof TargetLocation
        (location as TargetLocation).path.segments == ['address', 'geo', 'lat']
    }

    def 'child under an empty parent path is a single-segment target'() {
        when:
        def location = Location.child('', 'street')

        then:
        0 * _

        expect:
        (location as TargetLocation).path.segments == ['street']
    }

    def 'the default isReturnRoot is false for a location that is not a target root'() {
        when:
        def root = new ElementLocation('item').returnRoot

        then:
        0 * _

        expect:
        !root
    }
}
