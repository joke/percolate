package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.reactor.test.Rendering
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** {@link FluxContainer}: the sequence Flux. */
@Tag('unit')
class FluxContainerSpec extends Specification {

    static final String FLUX = 'reactor.core.publisher.Flux'

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    @Subject
    FluxContainer flux = new FluxContainer()

    def 'a Flux never contains null, and elements are mapped on a Flux'() {
        expect:
        !flux.acceptsNullElements()
        flux.intermediate() == FLUX
    }

    def 'it is the container of Flux'() {
        expect:
        flux.typeName() == 'reactor.core.publisher.Flux'
    }

    def 'it reads an array again for each subscriber'() {
        when:
        def read = flux.read(TypeUse.nonNull(type), ctx)

        then:
        1 * ctx.isArray { it.type.is(type) } >> true
        0 * _

        expect:
        Rendering.text(read.get(), Rendering.of('a')) == 'reactor.core.publisher.Flux.fromArray(a)'
    }

    def 'it reads a collection, and leaves each other source to its own open: #collection'() {
        when:
        def read = flux.read(TypeUse.nonNull(type), ctx)

        then:
        1 * ctx.isArray { it.type.is(type) } >> false
        1 * ctx.isAssignableToNamed({ it.type.is(type) }, 'java.util.Collection') >> collection
        0 * _

        expect:
        read.map { Rendering.text(it, Rendering.of('s')) } == expected

        where:
        collection | expected
        true       | Optional.of('reactor.core.publisher.Flux.fromIterable(s)')
        false      | Optional.empty()
    }

    def 'it takes the elements of #intermediate'() {
        def closed = flux.close(intermediate, TypeUse.nonNull(type), ctx)

        expect:
        closed.map { Rendering.text(it, Rendering.of('e')) } == expected

        where:
        intermediate                  | expected
        'java.util.stream.Stream'     | Optional.of('reactor.core.publisher.Flux.fromStream(e)')
        'reactor.core.publisher.Flux' | Optional.of('e')
        'java.util.List'              | Optional.empty()
    }

    def 'one value becomes a Flux with that element'() {
        when:
        def code = flux.wrap(of(TypeUse.nonNull(type)), ctx).render(Rendering.of('x'))

        then:
        1 * ctx.isArray { it.type.is(type) } >> false
        0 * _

        expect:
        code.toString() == 'reactor.core.publisher.Flux.just(x)'
    }

    def 'an array becomes one element by the type argument'() {
        when:
        def code = flux.wrap(of(TypeUse.nonNull(type)), ctx).render(Rendering.of('x'))

        then:
        1 * ctx.isArray { it.type.is(type) } >> true
        1 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'T')
        0 * _

        expect:
        code.toString() == 'reactor.core.publisher.Flux.<p.T>just(x)'
    }

    private TypeUse of(final TypeUse element) {
        TypeUse.nonNull(Mock(TypeMirror), element)
    }
}
