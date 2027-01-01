package io.github.joke.percolate.spi.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.test.TestPresence
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class PresenceSpec extends Specification {

    Presence presence = new TestPresence()
    CodeContext context = Mock()
    CodeContext given = Mock()

    def 'a presence container cannot be read by default'() {
        expect:
        presence.valueOrNull().empty
        presence.asOptional().empty
    }

    def 'it adopts a different container through the value of that one'() {
        Presence other = Mock()
        Codegen read = Mock()

        when:
        def result = presence.adopt(other).render(context)

        then:
        1 * other.valueOrNull() >> Optional.of(read)
        1 * read.render(context) >> CodeBlock.of('optional.orElse(null)')
        1 * context.with(CodeBlock.of('optional.orElse(null)')) >> given
        1 * given.value() >> CodeBlock.of('optional.orElse(null)')
        0 * _

        expect:
        result.toString() == 'Box.ofNullable(optional.orElse(null))'
    }

    def 'it has no default by default, because its value cannot be read'() {
        Codegen value = Mock()

        when:
        def result = presence.withDefault(value)

        then:
        0 * _

        expect:
        result.empty
    }

    def 'a presence type whose value can be read wraps the value or the default'() {
        Codegen read = Mock()
        Codegen value = Mock()
        Presence readable = new TestPresence() {
            @Override
            Optional<Codegen> valueOrNull() {
                Optional.of(read)
            }
        }
        def filled = CodeBlock.of('java.util.Objects.requireNonNullElse(box.orNull(), d)')

        when:
        def result = readable.withDefault(value).get().render(context)

        then:
        1 * read.render(context) >> CodeBlock.of('box.orNull()')
        1 * value.render(context) >> CodeBlock.of('d')
        1 * context.with { it.toString() == filled.toString() } >> given
        1 * given.value() >> filled
        0 * _

        expect:
        result.toString() == 'Box.of(java.util.Objects.requireNonNullElse(box.orNull(), d))'
    }

    def '#operation calls the method of the container with the lambda of the only body'() {
        Body body = Mock()

        when:
        def result = presence."$operation"().render(context)

        then:
        1 * context.value() >> CodeBlock.of('box')
        1 * context.body() >> body
        1 * body.lambda() >> CodeBlock.of('v -> convert(v)')
        0 * _

        expect:
        CodeBlock.of('$L\n', result).toString() == "box.${operation}(v -> convert(v))\n"

        where:
        operation << ['map', 'flatMap']
    }
}
