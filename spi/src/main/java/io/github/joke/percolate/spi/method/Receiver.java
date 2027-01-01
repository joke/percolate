package io.github.joke.percolate.spi.method;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

public interface Receiver {
    CodeBlock asExpression();
}
