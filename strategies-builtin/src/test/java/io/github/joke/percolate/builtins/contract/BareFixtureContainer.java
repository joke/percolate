package io.github.joke.percolate.builtins.contract;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;

/** A container with a defect: it is created with a diamond, and its code does not state this. */
public final class BareFixtureContainer implements Presence {

    private static final ClassName IMPL = ClassName.get("examples.contract", "BareImpl");

    @Override
    public String typeName() {
        return "examples.contract.Bare";
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        return code -> CodeBlock.of("new $T<>($L)", IMPL, code.value());
    }

    @Override
    public Codegen ofNullable() {
        return wrap();
    }
}
