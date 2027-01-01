package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;

import static io.github.joke.percolate.spi.code.Codegen.inferred;

/**
 * Test-only presence type of a third party: {@code m.Crate}, which is created with a diamond. It is inert for each
 * other type.
 */
public final class CrateContainer implements Presence {

    private static final ClassName TYPE = ClassName.get("m", "CrateImpl");

    @Override
    public String typeName() {
        return "m.Crate";
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        return inferred(code -> CodeBlock.of("new $T<>($L)", TYPE, code.value()));
    }

    @Override
    public Codegen ofNullable() {
        return inferred(code -> CodeBlock.of("new $T<>($L)", TYPE, code.value()));
    }
}
