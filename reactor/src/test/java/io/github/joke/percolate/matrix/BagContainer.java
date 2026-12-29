package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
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
    public CodeBlock open(final CodeBlock sequence) {
        return CodeBlock.of("$L.stream()", sequence);
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$T.from($L)", TYPE, elements)).filter(code -> STREAM.equals(intermediate));
    }

    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        return CodeBlock.of("$T.from($T.of($L))", TYPE, Stream.class, value);
    }

    @Override
    public boolean acceptsNullElements() {
        return false;
    }
}
