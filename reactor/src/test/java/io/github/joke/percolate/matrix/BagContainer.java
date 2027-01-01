package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Test-only sequence of a third party: {@code m.Bag}, which cannot contain {@code null}. It is inert for each other
 * type.
 */
public final class BagContainer implements Sequence {

    private static final String BAG = "m.Bag";
    private static final String STREAM = "java.util.stream.Stream";
    private static final ClassName TYPE = ClassName.get("m", "Bag");

    @Override
    public String typeName() {
        return BAG;
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public Codegen open() {
        return code -> CodeBlock.of("$L.stream()", code.value());
    }

    @Override
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        return Optional.<Codegen>of(code -> CodeBlock.of("$T.from($L)", TYPE, code.value()))
                .filter(code -> STREAM.equals(intermediate));
    }

    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return code -> CodeBlock.of("$T.from($T.of($L))", TYPE, Stream.class, code.value());
    }

    @Override
    public boolean acceptsNullElements() {
        return false;
    }
}
