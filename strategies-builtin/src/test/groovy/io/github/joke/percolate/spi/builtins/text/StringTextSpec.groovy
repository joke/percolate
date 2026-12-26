package io.github.joke.percolate.spi.builtins.text

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** A text is the literal of a String, verbatim. A String has no conversion to or from a text. */
@Tag('unit')
class StringTextSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
    StringText form = new StringText()

    def 'it is the form of String: #matching'() {
        when:
        def matches = form.matches(type, ctx)

        then:
        1 * ctx.isType(type, 'java.lang.String') >> matching
        0 * _

        expect:
        matches == matching

        where:
        matching << [true, false]
    }

    def 'the literal is the text verbatim, also with spaces and quotes'() {
        when:
        def literal = form.literal(text, type, ctx)

        then:
        0 * _

        expect:
        literal.get().toString() == expected

        where:
        text      | expected
        'hello'   | '"hello"'
        ' hello ' | '" hello "'
        'a"b'     | '"a\\"b"'
    }

    def 'it has no direction'() {
        when:
        def toText = form.toText(CodeBlock.of('value'), type, ctx)
        def fromText = form.fromText(CodeBlock.of('text'), type, ctx)

        then:
        0 * _

        expect:
        toText.empty
        fromText.empty
    }
}
