package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionAnswer;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNull;

/** Test-only conversion with a defect for {@code examples.failing.Nil}. It is inert for each other type. */
public final class FailingFixtureConversion implements Conversion {

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        if (ctx.isType(goal.target().getType(), "examples.failing.Nil")) {
            requireNonNull(ctx.typeElementNamed("examples.failing.Absent"), "broken conversion");
        }
        return Stream.empty();
    }
}
