package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.test.TestPresence
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class PresenceSpec extends Specification {

    Presence presence = new TestPresence()

    def 'a presence container cannot be read by default'() {
        expect:
        presence.valueOrNull(CodeBlock.of('box')).empty
        presence.asOptional(CodeBlock.of('box')).empty
    }

    def 'it adopts a different container through the value of that one'() {
        Presence other = Mock()
        def value = CodeBlock.of('optional')

        when:
        def result = presence.adopt(other, value)

        then:
        1 * other.valueOrNull(value) >> Optional.of(CodeBlock.of('optional.orElse(null)'))
        0 * _

        expect:
        result.toString() == 'Box.ofNullable(optional.orElse(null))'
    }

    def 'map and flatMap call the method of the container'() {
        def container = CodeBlock.of('box')
        def body = CodeBlock.of('convert(v)')

        expect:
        CodeBlock.of('$L\n', presence.map(container, 'v', body)).toString() == 'box.map(v -> convert(v))\n'
        CodeBlock.of('$L\n', presence.flatMap(container, 'v', body)).toString() == 'box.flatMap(v -> convert(v))\n'
    }
}
