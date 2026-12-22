package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror

/**
 * {@link DemandView} unit-tested mock-only: each ProduceDemand accessor returns the field it was built with, and the
 * nullness oracle delegates to the resolver unchanged.
 */
@Tag('unit')
class DemandViewSpec extends Specification {

    TypeMirror targetType = Mock()
    Directive directive = Mock()
    NullabilityResolver resolver = Mock()
    Element scope = Mock()
    Scope demandScope = Mock()

    @Subject
    DemandView view = new DemandView(targetType, Nullability.NULLABLE, Optional.of(directive), ['street'] as Set,
            'street', resolver, demandScope)

    def 'accessors return the demand fields it was built with'() {
        when:
        def type = view.targetType()
        def nullness = view.targetNullness()
        def demandDirective = view.directive()
        def children = view.declaredChildren()
        def binding = view.bindingName()

        then:
        0 * _

        expect:
        type.is(targetType)
        nullness == Nullability.NULLABLE
        demandDirective.get().is(directive)
        children == ['street'] as Set
        binding == 'street'
    }

    def 'nullnessOf delegates to the resolver for the given type and scope'() {
        when:
        def nullness = view.nullnessOf(targetType, scope)

        then:
        1 * resolver.resolve(targetType, scope) >> Nullability.NON_NULL
        0 * _

        expect:
        nullness == Nullability.NON_NULL
    }

    def 'elementNullness resolves the element type at the type that declares the method of the scope'() {
        ExecutableElement method = Mock()
        Element declaring = Mock()
        def methodScope = new MethodScope(new ResolvedMethod(method, targetType, [], []))
        def view = new DemandView(targetType, Nullability.NON_NULL, Optional.empty(), [] as Set, '', resolver,
                methodScope)

        when:
        def nullness = view.elementNullness(targetType)

        then:
        1 * method.enclosingElement >> declaring
        1 * resolver.resolve(targetType, declaring) >> Nullability.NULLABLE
        0 * _

        expect:
        nullness == Nullability.NULLABLE
    }

    def 'declaringType walks from a nested scope up to its method scope'() {
        ExecutableElement method = Mock()
        Element declaring = Mock()
        Scope child = Mock()
        Scope grandChild = Mock()
        def methodScope = new MethodScope(new ResolvedMethod(method, targetType, [], []))

        when:
        def type = view.declaringType(grandChild)

        then:
        1 * grandChild.parent() >> Optional.of(child)
        1 * child.parent() >> Optional.of(methodScope)
        1 * method.enclosingElement >> declaring
        0 * _

        expect:
        type.is(declaring)
    }
}
