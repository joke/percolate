package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link StreamContainer}: the sequence Stream. */
@Tag('unit')
class StreamContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    @Subject
    StreamContainer stream = new StreamContainer()

    def 'it is the container of java.util.stream.Stream'() {
        expect:
        stream.typeName() == 'java.util.stream.Stream'
    }

    def 'its elements are mapped on itself, and it takes those of a stream only'() {
        def target = TypeUse.nonNull(type)

        expect:
        stream.intermediate() == 'java.util.stream.Stream'
        stream.close(stream.intermediate(), CodeBlock.of('s'), target, ctx) == Optional.of(CodeBlock.of('s'))
        stream.close('reactor.core.publisher.Flux', CodeBlock.of('s'), target, ctx).empty
        stream.copy(CodeBlock.of('s'), target, ctx).empty
    }

    def 'one value becomes a stream with that element: #array'() {
        when:
        def code = stream.wrap(CodeBlock.of('x'), of(TypeUse.nonNull(type)), ctx)

        then:
        1 * ctx.isArray(type) >> array
        0 * _

        expect:
        code.toString() == "java.util.stream.Stream.${factory}(x)"

        where:
        array | factory
        false | 'of'
        true  | 'ofNullable'
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
