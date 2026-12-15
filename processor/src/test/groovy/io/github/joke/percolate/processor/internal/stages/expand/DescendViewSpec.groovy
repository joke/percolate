package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.type.TypeMirror

/**
 * {@link DescendView} unit-tested mock-only: each DescendDemand accessor returns the field it was built with, and the
 * nullness oracle delegates to the resolver unchanged.
 */
@Tag('unit')
class DescendViewSpec extends Specification {

    TypeMirror parentType = Mock()
    Directive directive = Mock()
    NullabilityResolver resolver = Mock()
    Element scope = Mock()

    @Subject
    DescendView view = new DescendView(parentType, Nullability.NON_NULL, 'street', Optional.of(directive), resolver)

    def 'accessors return the descent fields it was built with'() {
        when:
        def parent = view.parentType()
        def nullness = view.parentNullness()
        def segment = view.segment()
        def descendDirective = view.directive()

        then:
        0 * _

        expect:
        parent.is(parentType)
        nullness == Nullability.NON_NULL
        segment == 'street'
        descendDirective.get().is(directive)
    }

    def 'nullnessOf delegates to the resolver for the given type and scope'() {
        when:
        def nullness = view.nullnessOf(parentType, scope)

        then:
        1 * resolver.resolve(parentType, scope) >> Nullability.NULLABLE
        0 * _

        expect:
        nullness == Nullability.NULLABLE
    }
}
