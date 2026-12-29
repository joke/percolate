package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;

/** Test-only sequence with a defect for {@code examples.failing.Bag}. It matches no other type. */
public final class FailingFixtureSequence implements Sequence {

    private static final String BAG = "examples.failing.Bag";

    @Override
    public String typeName() {
        return BAG;
    }

    @Override
    public String intermediate() {
        return "java.util.stream.Stream";
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        throw new IllegalStateException("broken sequence");
    }

    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        return value;
    }
}
