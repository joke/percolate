package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;

import static io.github.joke.percolate.spi.code.Codegen.inferred;

// tag::container[]
// A Crate is an interface, and a value is put into it with the constructor of CrateImpl.
public final class CrateContainer implements Presence {

    private static final ClassName CRATE_IMPL = ClassName.get("examples.extending", "CrateImpl");

    @Override
    public String typeName() {
        return "examples.extending.Crate";
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    // With a diamond, the compiler finds the type of the expression only from its place.
    @Override
    public Codegen wrap() {
        return inferred(code -> CodeBlock.of("new $T<>($L)", CRATE_IMPL, code.value()));
    }

    @Override
    public Codegen ofNullable() {
        return code -> CodeBlock.of("$T.ofNullable($L)", CRATE_IMPL, code.value());
    }
}
// end::container[]
