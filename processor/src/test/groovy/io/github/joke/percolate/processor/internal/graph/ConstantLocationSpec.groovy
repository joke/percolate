package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.graph.Location.Role.CONSTANT

@Tag('unit')
class ConstantLocationSpec extends Specification {

    @Subject
    ConstantLocation location = new ConstantLocation('42')

    def 'a constant origin carries the CONSTANT role'() {
        when:
        def role = location.role()

        then:
        0 * _

        expect:
        role == CONSTANT
    }

    def 'the segment embeds the raw literal and the slot is the fixed name constant'() {
        when:
        def segment = location.segment()
        def slot = location.slotName()

        then:
        0 * _

        expect:
        segment == 'const[42]'
        slot == 'constant'
        location.raw == '42'
    }
}
