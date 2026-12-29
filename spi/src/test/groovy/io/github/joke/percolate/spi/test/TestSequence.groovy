package io.github.joke.percolate.spi.test

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse

/** A sequence that states only what it must, so that each default of {@link Sequence} stays in effect. */
class TestSequence implements Sequence {

    @Override
    String typeName() {
        'x.TestSequence'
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
    CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        value
    }
}
