package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.internal.stages.CompleteTypes
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.method.CallableMethods
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/** The ResolveCtx of one mapper. */
@Tag('unit')
class ResolveCtxFactorySpec extends Specification {

    ProcessorOptions options = Mock()
    MapperContext context = Mock()
    Elements elements = Mock()
    CompleteTypes completeTypes = Mock()
    ResolveCtxFactory factory = new ResolveCtxFactory(
            Mock(Types), elements, Mock(NullabilityResolver), options, [], Mock(TextForms), completeTypes)

    def 'the ResolveCtx reads the callable methods and the options of this mapper'() {
        TypeElement mapperType = Mock()
        CallableMethods methods = Mock()

        when:
        def ctx = factory.of(context)

        then:
        1 * context.callableMethods >> methods
        1 * options.raw >> [key: 'value']
        1 * context.mapperType >> mapperType
        1 * elements.getPackageOf(mapperType) >> Mock(PackageElement)
        0 * _

        expect:
        ctx.option('key') == Optional.of('value')
        ctx.callableMethods().is(methods)
    }
}
