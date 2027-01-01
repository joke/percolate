package io.github.joke.percolate.spi.test

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.container.Presence

/** A presence container that states only what it must, so that each default of {@link Presence} stays in effect. */
class TestPresence implements Presence {

    @Override
    String typeName() {
        'x.TestPresence'
    }

    @Override
    boolean acceptsNull() {
        false
    }

    @Override
    Codegen wrap() {
        { CodeContext code -> CodeBlock.of('Box.of($L)', code.value()) } as Codegen
    }

    @Override
    Codegen ofNullable() {
        { CodeContext code -> CodeBlock.of('Box.ofNullable($L)', code.value()) } as Codegen
    }
}
