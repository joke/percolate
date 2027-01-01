package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.type.TypeUse;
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
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return CodeContext::value;
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        return CodeContext::value;
    }

    @Override
    public Codegen ofNullable() {
        return CodeContext::value;
    }
}
