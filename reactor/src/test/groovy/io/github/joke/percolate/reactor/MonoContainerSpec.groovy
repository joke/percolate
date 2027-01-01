package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.reactor.test.Rendering
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.code.CodeContext
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link MonoContainer}: the presence type Mono. */
@Tag('unit')
class MonoContainerSpec extends Specification {

    static final String MONO = 'reactor.core.publisher.Mono'

    TypeMirror type = Mock()

    @Subject
    MonoContainer mono = new MonoContainer()

    def 'its functions take no value that is null'() {
        expect:
        !mono.acceptsNull()
    }

    def 'it is the container of Mono'() {
        expect:
        mono.typeName() == 'reactor.core.publisher.Mono'
    }

    def 'it wraps a value and a value that can be null'() {
        expect:
        Rendering.text(mono.wrap(), Rendering.of('x')) == 'reactor.core.publisher.Mono.just(x)'
        Rendering.text(mono.ofNullable(), Rendering.of('x')) == 'reactor.core.publisher.Mono.justOrEmpty(x)'
    }

    def 'it takes an Optional as it is'() {
        Presence other = Mock()
        Codegen asOptional = Mock()

        when:
        def code = mono.adopt(other).render(Rendering.of('o'))

        then:
        1 * other.asOptional() >> Optional.of(asOptional)
        1 * asOptional.render { CodeContext context -> context.value() == CodeBlock.of('o') } >> CodeBlock.of('o')
        0 * _

        expect:
        code.toString() == 'reactor.core.publisher.Mono.justOrEmpty(o)'
    }

    def 'an empty Mono gets the default without blocking'() {
        Codegen value = Mock()

        when:
        def code = mono.withDefault(value).get().render(Rendering.of('m'))

        then:
        1 * value.render { CodeContext context -> context.value() == CodeBlock.of('m') } >> CodeBlock.of('d')
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'm.defaultIfEmpty(d)\n'
    }

    def 'of another presence type it takes the value or null'() {
        Presence other = Mock()
        Codegen read = Mock()

        when:
        def code = mono.adopt(other).render(Rendering.of('o'))

        then:
        1 * other.asOptional() >> Optional.empty()
        1 * other.valueOrNull() >> Optional.of(read)
        1 * read.render { CodeContext context -> context.value() == CodeBlock.of('o') } >> CodeBlock.of('o.get()')
        0 * _

        expect:
        code.toString() == 'reactor.core.publisher.Mono.justOrEmpty(java.util.Optional.ofNullable(o.get()))'
    }
}
