package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Presence;

/** Test-only presence type with a defect for {@code examples.failing.Maybe}. It matches no other type. */
public final class FailingFixturePresence implements Presence {

    private static final String MAYBE = "examples.failing.Maybe";

    @Override
    public String typeName() {
        return MAYBE;
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        throw new IllegalStateException("broken presence");
    }

    @Override
    public Codegen ofNullable() {
        throw new IllegalStateException("broken presence");
    }
}
