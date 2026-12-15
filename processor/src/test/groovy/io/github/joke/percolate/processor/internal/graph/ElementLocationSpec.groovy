package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.graph.Location.Role.LEAF

@Tag('unit')
class ElementLocationSpec extends Specification {

    @Subject
    ElementLocation element = new ElementLocation('item')

    def 'the default element location is named element'() {
        when:
        def defaulted = new ElementLocation()

        then:
        0 * _

        expect:
        defaulted.name == 'element'
    }

    def 'an element is a LEAF whose segment and slot both carry its name'() {
        when:
        def role = element.role()
        def segment = element.segment()
        def slot = element.slotName()

        then:
        0 * _

        expect:
        role == LEAF
        segment == 'elem(item)'
        slot == 'item'
        element.name == 'item'
    }

    def 'an element is never a return root'() {
        when:
        def root = element.returnRoot

        then:
        0 * _

        expect:
        !root
    }

    def 'toString names the element'() {
        when:
        def text = element.toString()

        then:
        0 * _

        expect:
        text.contains('item')
    }
}
