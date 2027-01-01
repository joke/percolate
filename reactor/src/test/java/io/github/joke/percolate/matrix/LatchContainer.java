package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;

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
    public Codegen wrap() {
        return code -> CodeBlock.of("$T.of($L)", TYPE, code.value());
    }

    @Override
    public Codegen ofNullable() {
        return code -> CodeBlock.of("$T.ofNullable($L)", TYPE, code.value());
    }
}
