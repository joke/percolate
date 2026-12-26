package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** The directions of a {@link TextForm} that its author does not write. */
@Tag('unit')
class TextFormSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    TextForm form = new TextForm() {
        @Override
        boolean matches(final TypeMirror asked, final ResolveCtx c) {
            true
        }

        @Override
        Optional<CodeBlock> literal(final String text, final TypeMirror asked, final ResolveCtx c) {
            Optional.empty()
        }
    }

    def 'it has no direction by default'() {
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
