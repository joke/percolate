package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.Name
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
        TypeElement declaring = Mock()
        Name name = Stub() { toString() >> 'com.acme.Person' }

        when:
        def answer = new RecordingNullabilityResolver(resolver, context).resolve(type, member)

        then:
        1 * member.enclosingElement >> declaring
        1 * declaring.qualifiedName >> name
        _ * declaring.enclosingElement >> null
        1 * resolver.resolve(type, member) >> Nullability.NULLABLE
        0 * _

        expect:
        answer == Nullability.NULLABLE
        context.readClasses == ['com.acme.Person'] as Set
    }

    def 'records nothing for a scope outside each class'() {
        PackageElement pkg = Mock()

        when:
        def answer = new RecordingNullabilityResolver(resolver, context).resolve(type, pkg)

        then:
        1 * pkg.enclosingElement >> null
        1 * resolver.resolve(type, pkg) >> Nullability.NON_NULL
        0 * _

        expect:
        answer == Nullability.NON_NULL
        context.readClasses.empty
    }
}
