package io.github.joke.percolate.spi.conversion

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** The directions of a {@link TextForm} that its author does not write. */
@Tag('unit')
class TextFormSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeUse type = TypeUse.nonNull(Mock(TypeMirror))

    TextForm form = new TextForm() {
        @Override
        boolean matches(final TypeUse asked, final ResolveCtx c) {
            true
        }

        @Override
        Optional<CodeBlock> literal(final String text, final TypeUse asked, final ResolveCtx c) {
            Optional.empty()
        }
    }

    def 'it has no direction by default'() {
        when:
        def toText = form.toText(type, ctx)
        def fromText = form.fromText(type, ctx)

        then:
        0 * _

        expect:
        toText.empty
        fromText.empty
    }
}
