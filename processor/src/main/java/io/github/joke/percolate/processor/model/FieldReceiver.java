package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.method.Receiver;
import lombok.Value;

// The receiver of a method of a used type. The this. prefix keeps the field apart from a local or a parameter. The
// position is the one-based position of the type in uses: the engine reads it as the origin of a call, and no strategy
// can see it (design D2 of change select-by-cost-only).
@Value
public class FieldReceiver implements Receiver {
    String fieldName;
    int position;

    @Override
    public CodeBlock asExpression() {
        return CodeBlock.of("this.$N", fieldName);
    }
}
