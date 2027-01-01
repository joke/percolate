package io.github.joke.percolate.builtins.test

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.method.Receiver

final class FakeReceiver implements Receiver {

    static Receiver instance() {
        new FakeReceiver()
    }

    @Override
    CodeBlock asExpression() {
        CodeBlock.of('obj')
    }
}
