package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import spock.lang.Specification
import spock.lang.Tag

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
}
