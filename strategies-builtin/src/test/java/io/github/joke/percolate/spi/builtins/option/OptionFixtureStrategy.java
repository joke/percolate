package io.github.joke.percolate.spi.builtins.option;

import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.RuleStrategy;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.CompilerOption.oneOf;

/** Test-only strategy that only declares an option, so a spec can see that the compiler knows it. */
public final class OptionFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }

    @Override
    public Stream<CompilerOption> options() {
        return Stream.of(oneOf("money.scale", "2", "4"));
    }
}
