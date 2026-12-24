package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.graph.Location.Role.FREE

@Tag('unit')
class TargetLocationSpec extends Specification {

    @Subject
    TargetLocation nested = new TargetLocation(new TargetPath(['address', 'street']))

    def 'a target is a FREE value'() {
        when:
        def role = nested.role()

        then:
        0 * _

        expect:
        role == FREE
    }

    def 'the segment encodes the target path and the slot is its last segment'() {
        when:
        def segment = nested.segment()
        def slot = nested.slotName()

        then:
        0 * _

        expect:
        segment == 'tgt[address.street]'
        slot == 'street'
    }

    def 'a step has the path of its target, but a different segment'() {
        when:
        def step = nested.asStep()

        then:
        0 * _

        expect:
        step.path == nested.path
        step.step
        step.segment() == 'step[address.street]'
        step.slotName() == 'street'
        step.asStep() == step
    }

    def 'a location is a declared target if nothing else is said, and two locations are equal by path and kind'() {
        when:
        def same = new TargetLocation(new TargetPath(['address', 'street']))

        then:
        0 * _

        expect:
        !nested.step
        same == nested
        same.hashCode() == nested.hashCode()
        nested != nested.asStep()
        nested != new TargetLocation(new TargetPath(['address']))
    }

    def 'a step is at the same place as its target, and nothing else is'() {
        when:
        def places = [nested, nested.asStep(), new TargetLocation(new TargetPath(['address'])),
                      new SourceLocation(new AccessPath(['address', 'street']))].collect { nested.isSamePlace(it) }

        then:
        0 * _

        expect:
        places == [true, true, false, false]
        new ElementLocation().isSamePlace(new ElementLocation())
        !new ElementLocation().isSamePlace(new ElementLocation('other'))
    }

    def 'only the empty target path is a return root'() {
        when:
        def root = new TargetLocation(new TargetPath([])).returnRoot
        def nestedRoot = nested.returnRoot

        then:
        0 * _

        expect:
        root
        !nestedRoot
    }
}
