package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;

/**
 * Test-only presence type of a third party: the class {@code m.Parcel}, which is created as itself. Its diamond takes the
 * type from the value, so it states no form. It is inert for each other type.
 */
public final class ParcelContainer implements Presence {

    private static final ClassName TYPE = ClassName.get("m", "Parcel");

    @Override
    public String typeName() {
        return "m.Parcel";
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        return code -> CodeBlock.of("new $T<>($L)", TYPE, code.value());
    }

    @Override
    public Codegen ofNullable() {
        return wrap();
    }
}
