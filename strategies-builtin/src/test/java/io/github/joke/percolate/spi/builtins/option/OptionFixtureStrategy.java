package io.github.joke.percolate.spi.builtins.option;

import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.ExpansionStrategy;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.CompilerOption.oneOf;

/** Test-only strategy that only declares an option, so a spec can see that the compiler knows it. */
public final class OptionFixtureStrategy implements ExpansionStrategy {

    @Override
    public Stream<CompilerOption> options() {
        return Stream.of(oneOf("money.scale", "2", "4"));
    }
}
