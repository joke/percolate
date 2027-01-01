package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import java.util.Optional;

/**
 * Test-only presence type of a third party: {@code m.Box}, whose value can be read, and which cannot be given as an
 * {@code Optional}. It is inert for each other type.
 */
public final class BoxContainer implements Presence {

    private static final String BOX = "m.Box";
    private static final ClassName TYPE = ClassName.get("m", "Box");

    @Override
    public String typeName() {
        return BOX;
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

    @Override
    public Optional<Codegen> valueOrNull() {
        return Optional.of(code -> CodeBlock.of("$L.orNull()", code.value()));
    }
}
