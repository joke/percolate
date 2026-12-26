package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;

/** The inputs of a step with one premise, where a different expression stands for that premise. */
@RequiredArgsConstructor
public final class SingleValue implements IncomingValues {

    private final CodeBlock value;
    private final IncomingValues inputs;

    @Override
    public CodeBlock single() {
        return value;
    }

    @Override
    public CodeBlock byGroupPosition(final int idx) {
        return value;
    }

    @Override
    public CodeBlock byName(final String slotName) {
        return value;
    }

    @Override
    public CodeBlock member(final String dedupKey) {
        return inputs.member(dedupKey);
    }

    @Override
    public String lambdaName(final TypeMirror type) {
        return inputs.lambdaName(type);
    }
}
