package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Receiver;
import lombok.Value;

// The receiver of a method of a used type. The this. prefix keeps the field apart from a local or a parameter.
@Value
class FieldReceiver implements Receiver {
    String fieldName;

    @Override
    public CodeBlock asExpression() {
        return CodeBlock.of("this.$N", fieldName);
    }
}
