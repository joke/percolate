package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionAnswer;
import io.github.joke.percolate.spi.conversion.Goal;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNull;

/** Test-only conversion with a defect for {@code examples.failing.Nil}. It is inert for each other type. */
public final class FailingFixtureConversion implements Conversion {

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        if (ctx.isType(goal.target(), "examples.failing.Nil")) {
            requireNonNull(ctx.typeNamed("examples.failing.Absent").orElse(null), "broken conversion");
        }
        return Stream.empty();
    }
}
