package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.test.TestSequence
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class SequenceSpec extends Specification {

    Sequence sequence = new TestSequence()

    def 'a sequence is its own intermediate type by default'() {
        def value = CodeBlock.of('items')

        expect:
        sequence.open(value).is(value)
    }

    def 'a sequence reads no other source itself by default'() {
        expect:
        sequence.read(CodeBlock.of('items'), TypeUse.nonNull(Mock(TypeMirror)), Mock(ResolveCtx)).empty
    }

    def 'a sequence has no copy by default, and its elements can be null'() {
        expect:
        sequence.copy(CodeBlock.of('items'), TypeUse.nonNull(Mock(TypeMirror)), Mock(ResolveCtx)).empty
        sequence.acceptsNullElements()
    }
}
