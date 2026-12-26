package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/** The ResolveCtx of one mapper. */
@Tag('unit')
class ResolveCtxFactorySpec extends Specification {

    ProcessorOptions options = Mock()
    MapperContext context = Mock()
    ResolveCtxFactory factory = new ResolveCtxFactory(Mock(Types), Mock(Elements), Mock(NullabilityResolver), options, [])

    def 'the ResolveCtx reads the callable methods and the options of this mapper'() {
        when:
        def ctx = factory.of(context)

        then:
        1 * context.callableMethods >> null
        1 * options.raw >> [key: 'value']
        0 * _

        expect:
        ctx.option('key') == Optional.of('value')
    }

    def 'a type that lacks a supertype is a transient error of the mapper'() {
        TypeElement type = Mock()
        Name name = Mock()

        when:
        def diagnostic = factory.incompleteType(type)

        then:
        1 * type.qualifiedName >> name
        1 * name.toString() >> 'test.Target'
        0 * _

        expect:
        !diagnostic.permanent
        diagnostic.message == 'a supertype of test.Target does not exist, so percolate cannot see each of its members'
    }
}
