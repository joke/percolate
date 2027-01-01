package io.github.joke.percolate.builtins.value

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.builtins.test.Rendering
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.spi.code.Codegen.inferred

/** {@link CastPresence}: a presence type as another one adopts it. */
@Tag('unit')
class CastPresenceSpec extends Specification {

    Presence type = Mock()

    @Subject
    CastPresence presence = new CastPresence(type, ClassName.get(String))

    def 'an inferred read of the value has a cast to the content type'() {
        Codegen read = inferred { CodeContext code -> CodeBlock.of('read($L)', code.value()) }

        when:
        def cast = presence.valueOrNull().get()

        then:
        1 * type.valueOrNull() >> Optional.of(read)
        0 * _

        expect:
        cast.form() == Codegen.Form.EXPRESSION
        Rendering.text(cast, Rendering.of('o')) == '(java.lang.String) read(o)'
    }

    def 'an inferred read as an Optional has a cast to an Optional of the content type'() {
        Codegen read = inferred { CodeContext code -> CodeBlock.of('read($L)', code.value()) }

        when:
        def cast = presence.asOptional().get()

        then:
        1 * type.asOptional() >> Optional.of(read)
        0 * _

        expect:
        Rendering.text(cast, Rendering.of('o')) == '(java.util.Optional<java.lang.String>) read(o)'
    }

    def 'a read with a type of its own has no cast'() {
        Codegen read = Mock()

        when:
        def cast = presence.cast(read, ClassName.get(String))

        then:
        1 * read.form() >> Codegen.Form.EXPRESSION
        0 * _

        expect:
        cast.is(read)
    }

    def 'a presence type that does not accept null does not accept it as the other one sees it'() {
        when:
        def accepts = presence.acceptsNull()

        then:
        1 * type.acceptsNull() >> false
        0 * _

        expect:
        !accepts
    }

    def 'all other questions are those of the presence type'() {
        Presence other = Mock()
        Codegen wrap = Mock()
        Codegen ofNullable = Mock()
        Codegen value = Mock()
        Codegen withDefault = Mock()
        Codegen adopt = Mock()
        Codegen map = Mock()
        Codegen flatMap = Mock()

        when:
        def answers = [
                presence.typeName(),
                presence.acceptsNull(),
                presence.wrap(),
                presence.ofNullable(),
                presence.withDefault(value),
                presence.adopt(other),
                presence.map(),
                presence.flatMap(),
        ]

        then:
        1 * type.typeName() >> 'T'
        1 * type.acceptsNull() >> true
        1 * type.wrap() >> wrap
        1 * type.ofNullable() >> ofNullable
        1 * type.withDefault(value) >> Optional.of(withDefault)
        1 * type.adopt(other) >> adopt
        1 * type.map() >> map
        1 * type.flatMap() >> flatMap
        0 * _

        expect:
        answers == ['T', true, wrap, ofNullable, Optional.of(withDefault), adopt, map, flatMap]
    }
}
