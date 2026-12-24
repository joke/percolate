package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Directive
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link DemandView} unit-tested mock-only: each ProduceDemand accessor returns the field it was built with.
 */
@Tag('unit')
class DemandViewSpec extends Specification {

    TypeUse demanded = TypeUse.nullable(Mock(TypeMirror))
    Directive directive = Mock()
    TypeUse source = TypeUse.nonNull(Mock(TypeMirror))

    @Subject
    DemandView view = new DemandView(demanded, Optional.of(source), Optional.of(directive),
            ['street'] as Set, Optional.of("the target 'street'"), true)

    def 'accessors return the demand fields it was built with'() {
        when:
        def target = view.target()
        def demandSource = view.source()
        def demandDirective = view.directive()
        def children = view.declaredChildren()
        def declared = view.declaredTarget()
        def element = view.element

        then:
        0 * _

        expect:
        target.is(demanded)
        demandSource.get().is(source)
        demandDirective.get().is(directive)
        children == ['street'] as Set
        declared.get() == "the target 'street'"
        element
    }
}
