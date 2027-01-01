package io.github.joke.percolate.processor.internal.stages

import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.processor.test.FakeElements
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

@Tag('unit')
class RecordingNullabilityResolverSpec extends Specification {

    NullabilityResolver resolver = Mock()
    TypeMirror type = Mock()
    MapperContext context = new MapperContext(Mock(TypeElement))

    def 'records the class that declares the scope and gives the answer of the resolver'() {
        Element member = Mock()
        def declaring = FakeElements.simpleElement('com.acme.Person')

        when:
        def answer = new RecordingNullabilityResolver(resolver, context).resolve(type, member)

        then:
        1 * member.enclosingElement >> declaring
        1 * resolver.resolve(type, member) >> TypeUse.nullable(type)
        0 * _

        expect:
        answer == TypeUse.nullable(type)
        context.readClasses == ['com.acme.Person'] as Set
    }

    def 'records nothing for a scope outside each class'() {
        PackageElement pkg = Mock()

        when:
        def answer = new RecordingNullabilityResolver(resolver, context).resolve(type, pkg)

        then:
        1 * pkg.enclosingElement >> null
        1 * resolver.resolve(type, pkg) >> TypeUse.nonNull(type)
        0 * _

        expect:
        answer == TypeUse.nonNull(type)
        context.readClasses.empty
    }

    def 'the nullness of an annotation is the answer of the resolver, and records nothing'() {
        TypeMirror type = Mock()

        when:
        def nullness = new RecordingNullabilityResolver(resolver, context).annotatedNullness(type)

        then:
        1 * resolver.annotatedNullness(type) >> Optional.of(Nullability.NULLABLE)
        0 * _

        expect:
        nullness.get() == Nullability.NULLABLE
    }
}
