package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.spi.Extension;

/** Test-only: it cannot be created. No service file of the tests names it. */
public final class ThrowingConstructorExtension implements Extension {

    public ThrowingConstructorExtension() {
        throw new IllegalStateException("broken constructor");
    }
}
