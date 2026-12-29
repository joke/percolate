package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Presence;

/** Test-only presence type with a defect for {@code examples.failing.Maybe}. It matches no other type. */
public final class FailingFixturePresence implements Presence {

    private static final String MAYBE = "examples.failing.Maybe";

    @Override
    public String typeName() {
        return MAYBE;
    }

    @Override
    public Nullability contentNullness() {
        return Nullability.NON_NULL;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        throw new IllegalStateException("broken presence");
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        throw new IllegalStateException("broken presence");
    }
}
