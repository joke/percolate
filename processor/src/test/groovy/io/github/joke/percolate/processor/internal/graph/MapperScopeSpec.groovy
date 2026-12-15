package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class MapperScopeSpec extends Specification {

    @Subject
    Scope scope = MapperScope.INSTANCE

    def 'the mapper root encodes as mapper'() {
        when:
        def encoded = scope.encode()

        then:
        0 * _

        expect:
        encoded == 'mapper'
    }

    def 'the mapper root is the tree root: it has no parent and declares no inputs'() {
        when:
        def parent = scope.parent()
        def declarations = scope.inputDecls().toList()

        then:
        0 * _

        expect:
        !parent.present
        declarations.empty
    }
}
