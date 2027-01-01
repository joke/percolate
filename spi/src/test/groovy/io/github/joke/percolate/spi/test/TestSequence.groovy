package io.github.joke.percolate.spi.test

import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse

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
    Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        Optional.of({ CodeContext code -> code.value() } as Codegen)
    }

    @Override
    Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        { CodeContext code -> code.value() } as Codegen
    }
}
