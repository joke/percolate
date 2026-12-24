package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Directive
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link DescendView} unit-tested mock-only: each DescendDemand accessor returns the field it was built with.
 */
@Tag('unit')
class DescendViewSpec extends Specification {

    TypeUse parentUse = TypeUse.nonNull(Mock(TypeMirror))
    Directive directive = Mock()

    @Subject
    DescendView view = new DescendView(parentUse, 'street', Optional.of(directive))

    def 'accessors return the descent fields it was built with'() {
        when:
        def parent = view.parent()
        def segment = view.segment()
        def descendDirective = view.directive()

        then:
        0 * _

        expect:
        parent.is(parentUse)
        segment == 'street'
        descendDirective.get().is(directive)
    }
}
