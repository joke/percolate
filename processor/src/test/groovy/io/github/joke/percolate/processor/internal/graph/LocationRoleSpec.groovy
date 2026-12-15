package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class LocationRoleSpec extends Specification {

    def 'TargetLocation is FREE (return root and named target alike)'() {
        when:
        def root = new TargetLocation(TargetPath.of('')).role()
        def named = new TargetLocation(TargetPath.of('name')).role()

        then:
        0 * _

        expect:
        root == Location.Role.FREE
        named == Location.Role.FREE
    }

    def 'a single-segment SourceLocation is a LEAF (a parameter root)'() {
        when:
        def role = new SourceLocation(AccessPath.of('p')).role()

        then:
        0 * _

        expect:
        role == Location.Role.LEAF
    }

    def 'a multi-segment SourceLocation is ACCESS (an accessor chain)'() {
        when:
        def role = new SourceLocation(new AccessPath(['p', 'address', 'street'])).role()

        then:
        0 * _

        expect:
        role == Location.Role.ACCESS
    }

    def 'an ElementLocation is a LEAF (a container element root)'() {
        when:
        def role = new ElementLocation().role()

        then:
        0 * _

        expect:
        role == Location.Role.LEAF
    }

    def 'a ConstantLocation is CONSTANT'() {
        when:
        def role = new ConstantLocation('42').role()

        then:
        0 * _

        expect:
        role == Location.Role.CONSTANT
    }
}
