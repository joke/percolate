package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.generate.component.ComponentModel
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.util.Elements

@Tag('unit')
class ComponentModelResolverSpec extends Specification {

    ComponentModel plain = Mock()
    ComponentModel spring = Mock()
    Elements elements = Mock()
    @Subject
    ComponentModelResolver resolver = Spy(constructorArgs: [[plain, spring], 'spring', elements])

    TypeElement mapperType = Mock()
    def ctx = new MapperContext(mapperType)

    def 'resolve returns the model that carries the selected token'() {
        when:
        def result = resolver.resolve(ctx)

        then:
        1 * plain.token() >> 'default'
        1 * spring.token() >> 'spring'
        1 * resolver.missingTypes(spring) >> []
        1 * resolver._
        0 * _

        expect:
        result.get().is(spring)
        ctx.diagnostics.empty
    }

    def 'resolve reports an unknown token at the mapper type as a permanent error'() {
        when:
        def result = resolver.resolve(ctx)

        then:
        1 * plain.token() >> 'default'
        1 * spring.token() >> 'other'
        1 * resolver.unknownModel() >> 'no such model'
        1 * resolver._
        0 * _

        expect:
        !result.present
        ctx.diagnostics*.message == ['no such model']
        ctx.diagnostics*.permanent == [true]
    }

    def 'resolve reports each missing type and returns no model'() {
        when:
        def result = resolver.resolve(ctx)

        then:
        1 * plain.token() >> 'default'
        1 * spring.token() >> 'spring'
        1 * resolver.missingTypes(spring) >> ['first', 'second']
        1 * resolver._
        0 * _

        expect:
        !result.present
        ctx.diagnostics*.message == ['first', 'second']
        ctx.diagnostics*.permanent == [true, true]
    }

    def 'unknownModel names the token, the option and every accepted token'() {
        when:
        def message = new ComponentModelResolver([plain, spring], 'sprnig', elements).unknownModel()

        then:
        1 * plain.token() >> 'default'
        1 * spring.token() >> 'spring'
        0 * _

        expect:
        message == "unknown component model 'sprnig' in option percolate.component.model: " +
                'accepted values are default, spring'
    }

    def 'missingTypes names each absent class and constructor annotation with the model token'() {
        when:
        def problems = resolver.missingTypes(spring)

        then:
        1 * spring.typeAnnotations() >> [ClassName.get('a.b', 'Type')]
        1 * spring.constructorAnnotations() >> [ClassName.get('a.b', 'Constructor')]
        1 * elements.getTypeElement('a.b.Type') >> null
        1 * elements.getTypeElement('a.b.Constructor') >> null
        2 * spring.token() >> 'spring'
        1 * resolver._
        0 * _

        expect:
        problems == [
                "component model 'spring' needs a.b.Type, which is not on the compile classpath",
                "component model 'spring' needs a.b.Constructor, which is not on the compile classpath"
        ]
    }

    def 'missingTypes is empty when the annotation is on the classpath'() {
        TypeElement annotation = Mock()

        when:
        def problems = resolver.missingTypes(spring)

        then:
        1 * spring.typeAnnotations() >> [ClassName.get('a.b', 'Type')]
        1 * spring.constructorAnnotations() >> []
        1 * elements.getTypeElement('a.b.Type') >> annotation
        1 * resolver._
        0 * _

        expect:
        problems.empty
    }

    def 'missingTypes is empty for a model without annotations'() {
        when:
        def problems = resolver.missingTypes(plain)

        then:
        1 * plain.typeAnnotations() >> []
        1 * plain.constructorAnnotations() >> []
        1 * resolver._
        0 * _

        expect:
        problems.empty
    }
}
