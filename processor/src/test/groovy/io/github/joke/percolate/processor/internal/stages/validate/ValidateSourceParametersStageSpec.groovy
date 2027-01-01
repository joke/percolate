package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.directive.Visibility
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind

/** Two parameters of one method under one name are an error, at each parameter after the first. */
@Tag('unit')
class ValidateSourceParametersStageSpec extends Specification {

    @Subject
    ValidateSourceParametersStage stage = new ValidateSourceParametersStage()

    TypeElement mapperType = Mock()
    def ctx = new MapperContext(mapperType)

    def 'run is a no-op when the context has no method directives'() {
        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'run validates every method installed on the context'() {
        def first = param('a')
        def second = param('b')
        def method = methodWithParam(first, second)
        ctx.methodDirectives = [directivesWithOverrides(method, [override(first, 'x'), override(second, 'x')])]

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        ctx.isBroken(method.method)
    }

    def 'two parameters published under one name are diagnosed at the second occurrence'() {
        def first = param('a')
        def second = param('b')
        def method = methodWithParam(first, second)
        def overrides = [override(first, 'ctx'), override(second, 'ctx')]

        when:
        stage.validate(directivesWithOverrides(method, overrides), ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        with(ctx.diagnostics[0]) {
            permanent
            message.contains("two parameters have the name 'ctx'")
            Subjects.resolve(position, mapperType).element.is(second)
        }
    }

    def 'a published name colliding with another parameter own simple name is diagnosed'() {
        def order = param('order')
        def renamed = param('o')
        def method = methodWithParam(order, renamed)

        when:
        stage.validate(directivesWithOverrides(method, [override(renamed, 'order')]), ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        ctx.diagnostics[0].message.contains("two parameters have the name 'order'")
    }

    def 'distinct published names produce no duplicate diagnostic'() {
        def first = param('a')
        def second = param('b')
        def method = methodWithParam(first, second)
        def overrides = [override(first, 'ctx'), override(second, 'other')]

        when:
        stage.validate(directivesWithOverrides(method, overrides), ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'three parameters under one name are diagnosed once per occurrence after the first'() {
        def first = param('a')
        def second = param('b')
        def third = param('c')
        def method = methodWithParam(first, second, third)
        def overrides = [override(first, 'ctx'), override(second, 'ctx'), override(third, 'ctx')]

        when:
        stage.validate(directivesWithOverrides(method, overrides), ctx)

        then:
        0 * _

        expect:
        ctx.diagnostics.size() == 2
        ctx.diagnostics.every { it.message.contains("two parameters have the name 'ctx'") }
    }

    private static ScopeInputOverride override(final VariableElement parameter, final String name) {
        new ScopeInputOverride(parameter, name, Visibility.INHERITED)
    }

    private ResolvedMethod methodWithParam(final VariableElement... parameters) {
        FakeElements.resolved(FakeElements.method('map', FakeType.marker(TypeKind.VOID), parameters))
    }

    private VariableElement param(final String paramName) {
        FakeElements.param(paramName, FakeType.declared('Object'))
    }

    private MethodDirectives directivesWithOverrides(
            final ResolvedMethod method, final List<ScopeInputOverride> overrides) {
        new MethodDirectives(method, [], [:], overrides, [])
    }
}
