package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.directive.Visibility
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives

/** Which parameters of a method are its sources. */
@Tag('unit')
class MethodSourcesSpec extends Specification {

    MethodSources sources = new MethodSources()

    ExecutableElement element = Stub()
    VariableElement dto = Stub()
    VariableElement tenant = Stub()
    ExecutableElement single = Stub()
    Name dtoName = Stub()
    TypeMirror dtoType = Mock()
    TypeMirror tenantType = Mock()

    def setup() {
        element.parameters >> [dto, tenant]
        single.parameters >> [dto]
        dto.simpleName >> dtoName
        dtoName.toString() >> 'dto'
    }

    def 'an ambient parameter is no source, and a published name counts'() {
        def method = new ResolvedMethod(element, Mock(TypeMirror), [dtoType, tenantType], [])
        def overrides = [new ScopeInputOverride(tenant, 'client', Visibility.INHERITED)]
        def given = directives(method, [scope: overrides])

        expect:
        sources.types(given) == [dtoType]
        sources.names(given) == ['dto']
        sources.ambient(given) == ['client'] as Set
        sources.name(given, tenant) == 'client'
    }

    def 'a published name that is not ambient stays a source'() {
        def method = new ResolvedMethod(single, Mock(TypeMirror), [dtoType], [])
        def given = directives(method, [scope: [new ScopeInputOverride(dto, 'in', Visibility.LOCAL)]])

        expect:
        sources.ambient(given) == [] as Set
        sources.names(given) == ['in']
    }
}
