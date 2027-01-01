package io.github.joke.percolate.builtins.assembly;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.type.TypeUse;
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
                .filter(reason -> ctx.simpleName(target).endsWith("Factoryless"));
    }
}
