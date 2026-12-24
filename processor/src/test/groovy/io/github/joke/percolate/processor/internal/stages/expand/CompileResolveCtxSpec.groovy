package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/**
 * {@link CompileResolveCtx} unit-tested mock-only: it hands back the injected javac utilities and callable methods
 * as-is, and answers the raw option lookup from the option map, empty when the key is absent. The use of a type at its declaration is
 * the answer of the resolver.
 */
@Tag('unit')
class CompileResolveCtxSpec extends Specification {

    Elements elements = Mock()
    Types types = Mock()
    CallableMethods callableMethods = Mock()
    NullabilityResolver resolver = Mock()

    @Subject
    CompileResolveCtx ctx = new CompileResolveCtx(elements, types, callableMethods, ['percolate.zone': 'UTC'], resolver)

    def 'exposes the injected types, elements and callable methods unchanged'() {
        when:
        def resolvedTypes = ctx.types()
        def resolvedElements = ctx.elements()
        def resolvedCallables = ctx.callableMethods()

        then:
        0 * _

        expect:
        resolvedTypes.is(types)
        resolvedElements.is(elements)
        resolvedCallables.is(callableMethods)
    }

    def 'callable methods are absent when none were injected'() {
        def bare = new CompileResolveCtx(elements, types, null, [:], resolver)

        when:
        def resolved = bare.callableMethods()

        then:
        0 * _

        expect:
        resolved == null
    }

    def 'option returns the raw value when present and is empty when absent'() {
        when:
        def zone = ctx.option('percolate.zone')
        def missing = ctx.option('percolate.missing')

        then:
        0 * _

        expect:
        zone == Optional.of('UTC')
        missing.empty
    }

    def 'typeUse is the answer of the resolver for the type at its declaration'() {
        TypeMirror type = Mock()
        Element declaration = Mock()
        def use = TypeUse.nullable(type)

        when:
        def answer = ctx.typeUse(type, declaration)

        then:
        1 * resolver.resolve(type, declaration) >> use
        0 * _

        expect:
        answer.is(use)
    }
}
