package io.github.joke.percolate.spi.builtins.option;

import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.ExpansionStrategy;
import java.util.stream.Stream;

/** Test-only strategy that only declares an option, so a spec can see that the compiler knows it. */
public final class OptionFixtureStrategy implements ExpansionStrategy {

    @Override
    public Stream<CompilerOption> options() {
        return Stream.of(CompilerOption.oneOf("money.scale", "2", "4"));
    }
}
