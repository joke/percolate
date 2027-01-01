package io.github.joke.percolate.spi.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.test.TestSequence
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class SequenceSpec extends Specification {

    Sequence sequence = new TestSequence()

    def 'a sequence is its own intermediate type by default'() {
        CodeContext context = Mock()

        when:
        def opened = sequence.open().render(context)

        then:
        1 * context.value() >> CodeBlock.of('items')
        0 * _

        expect:
        opened == CodeBlock.of('items')
    }

    def 'a sequence reads no other source itself by default'() {
        expect:
        sequence.read(TypeUse.nonNull(Mock(TypeMirror)), Mock(ResolveCtx)).empty
    }

    def 'a sequence has no copy by default, and its elements can be null'() {
        expect:
        sequence.copy(TypeUse.nonNull(Mock(TypeMirror)), Mock(ResolveCtx)).empty
        sequence.acceptsNullElements()
    }
}
