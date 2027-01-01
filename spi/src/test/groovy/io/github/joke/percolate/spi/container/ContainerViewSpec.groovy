package io.github.joke.percolate.spi.container

import io.github.joke.percolate.spi.test.TestPresence
import io.github.joke.percolate.spi.test.TestSequence
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class ContainerViewSpec extends Specification {

    TypeUse element = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse type = TypeUse.nonNull(Mock(TypeMirror), element)

    def 'the element of a view is the first type argument'() {
        expect:
        new ContainerView(new TestSequence(), type).element() == element
    }

    def 'the kind of a view is the kind of its container: #kind'() {
        def view = new ContainerView(container, type)

        expect:
        view.sequence == sequence
        view.presence == !sequence

        where:
        kind       | container          | sequence
        'sequence' | new TestSequence() | true
        'presence' | new TestPresence() | false
    }
}
