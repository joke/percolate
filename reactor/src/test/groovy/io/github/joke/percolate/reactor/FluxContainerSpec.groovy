package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link FluxContainer}: the sequence Flux. */
@Tag('unit')
class FluxContainerSpec extends Specification {

    static final String FLUX = 'reactor.core.publisher.Flux'

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    @Subject
    FluxContainer flux = new FluxContainer()

    def 'a Flux never contains null'() {
        expect:
        flux.typeNames() == [FLUX] as Set
        !flux.acceptsNullElements()
        flux.intermediate() == FLUX
    }

    def 'it matches a Flux only: #matches'() {
        when:
        def result = flux.matches(type, ctx)

        then:
        1 * ctx.isType(type, FLUX) >> matches
        0 * _

        expect:
        result == matches

        where:
        matches << [true, false]
    }

    def 'the declaration is the type of the classpath, if there is one'() {
        when:
        def result = flux.erasure(ctx)

        then:
        1 * ctx.typeElementNamed(FLUX) >> found
        0 * _

        expect:
        result == Optional.ofNullable(found)

        where:
        found << [Mock(TypeElement), null]
    }

    def 'it takes the elements of #intermediate'() {
        def closed = flux.close(intermediate, CodeBlock.of('e'), TypeUse.nonNull(type), ctx)

        expect:
        closed.map { CodeBlock.of('$L\n', it).toString() } == expected

        where:
        intermediate                  | expected
        'java.util.stream.Stream'     | Optional.of('reactor.core.publisher.Flux.fromStream(e)\n')
        'reactor.core.publisher.Flux' | Optional.of('e\n')
        'java.util.List'              | Optional.empty()
    }

    def 'one value becomes a Flux with that element'() {
        expect:
        flux.wrap(CodeBlock.of('x'), TypeUse.nonNull(type), ctx).toString() == 'reactor.core.publisher.Flux.just(x)'
    }
}
