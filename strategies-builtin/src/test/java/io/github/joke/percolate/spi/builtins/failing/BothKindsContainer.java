package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;

/** Test-only: a sequence that is also a presence type. No service file of the tests names it. */
public final class BothKindsContainer implements Sequence, Presence {

    @Override
    public String typeName() {
        return "examples.failing.BothKinds";
    }

    @Override
    public String intermediate() {
        return "java.util.stream.Stream";
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        return value;
    }

    @Override
    public Nullability contentNullness() {
        return Nullability.NON_NULL;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        return value;
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        return value;
    }
}
