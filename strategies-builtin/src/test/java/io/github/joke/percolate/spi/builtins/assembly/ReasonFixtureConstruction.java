package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.spi.Construction;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Test-only form of a third party that applies to no type. It gives its reason only for a type whose name ends in
 * {@code Factoryless}, so it is inert for each other test.
 */
public final class ReasonFixtureConstruction implements Construction {

    @Override
    public Stream<Shape> constructions(final TypeUse target, final ResolveCtx ctx) {
        return Stream.empty();
    }

    @Override
    public Optional<String> unavailable(final TypeUse target, final ResolveCtx ctx) {
        return Optional.of("it has no static method of")
                .filter(reason -> ctx.simpleName(target.getType()).endsWith("Factoryless"));
    }
}
