package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class DepSpec extends Specification {

    def 'a port dependency carries the port id it feeds'() {
        when:
        def dep = Dep.port('a')

        then:
        0 * _

        expect:
        dep.portId == Optional.of('a')
        !dep.elementEdge
    }

    def 'an output dependency carries no port id'() {
        when:
        def dep = Dep.output()

        then:
        0 * _

        expect:
        dep.portId.empty
        !dep.elementEdge
    }

    def 'an element edge carries no port id, and says what it is'() {
        when:
        def dep = Dep.element()

        then:
        0 * _

        expect:
        dep.portId.empty
        dep.elementEdge
    }

    def 'equality is instance identity, so parallel deps to one port stay distinct'() {
        def dep = Dep.port('a')

        when:
        def same = dep == dep
        def other = dep == Dep.port('a')

        then:
        0 * _

        expect:
        same
        !other
        dep.hashCode() == dep.hashCode()
    }

    def 'toString names the port id it carries'() {
        when:
        def text = Dep.port('a').toString()

        then:
        0 * _

        expect:
        text.contains('Optional[a]')
    }
}
