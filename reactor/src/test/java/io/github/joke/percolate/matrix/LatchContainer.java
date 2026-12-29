package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Presence;

/**
 * Test-only presence type of a third party whose value cannot be read: {@code m.Latch}. It is inert for each other
 * type.
 */
public final class LatchContainer implements Presence {

    private static final String LATCH = "m.Latch";
    private static final ClassName TYPE = ClassName.get("m", "Latch");

    @Override
    public String typeName() {
        return LATCH;
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        return CodeBlock.of("$T.of($L)", TYPE, value);
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        return CodeBlock.of("$T.ofNullable($L)", TYPE, value);
    }
}
