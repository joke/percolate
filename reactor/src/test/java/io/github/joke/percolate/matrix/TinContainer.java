package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import java.util.Optional;

import static io.github.joke.percolate.spi.code.Codegen.inferred;

/**
 * Test-only presence type of a third party: {@code m.Tin}, which is created with a diamond. Its value is read with
 * generic methods, whose types the compiler finds only from their places. It is inert for each other type.
 */
public final class TinContainer implements Presence {

    private static final ClassName TYPE = ClassName.get("m", "TinImpl");

    @Override
    public String typeName() {
        return "m.Tin";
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
        return wrap();
    }

    @Override
    public Optional<Codegen> valueOrNull() {
        return Optional.of(inferred(code -> CodeBlock.of("$T.read($L)", ClassName.get("m", "Tins"), code.value())));
    }

    @Override
    public Optional<Codegen> asOptional() {
        return Optional.of(inferred(code -> CodeBlock.of("$T.optional($L)", ClassName.get("m", "Tins"), code.value())));
    }
}
