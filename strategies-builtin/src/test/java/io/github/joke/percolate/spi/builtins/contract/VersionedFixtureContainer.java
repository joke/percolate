package io.github.joke.percolate.spi.builtins.contract;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Presence;

/** A container of a third party whose code asks for the source version. */
public final class VersionedFixtureContainer implements Presence {

    private static final ClassName TYPE = ClassName.get("examples.contract", "Versioned");

    @Override
    public String typeName() {
        return "examples.contract.Versioned";
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        return code -> CodeBlock.of("$T.of($S, $L)", TYPE, code.sourceVersion().name(), code.value());
    }

    @Override
    public Codegen ofNullable() {
        return wrap();
    }
}
