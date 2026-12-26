package io.github.joke.percolate.spi.test

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** A sequence that states only what it must, so that each default of {@link Sequence} stays in effect. */
class TestSequence implements Sequence {

    @Override
    boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        false
    }

    @Override
    Optional<TypeElement> erasure(final ResolveCtx ctx) {
        Optional.empty()
    }

    @Override
    String intermediate() {
        'java.util.stream.Stream'
    }

    @Override
    Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        Optional.of(elements)
    }

    @Override
    CodeBlock wrap(final CodeBlock value, final TypeUse element, final ResolveCtx ctx) {
        value
    }
}
