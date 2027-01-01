package io.github.joke.percolate.builtins.contract;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;

/** A rule with a defect: two premises have one name. */
public final class TwinNameFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var text = ctx.typeNamed("java.lang.String");
        if (!ctx.isType(goal.target(), "examples.contract.Twin") || text.isEmpty()) {
            return Stream.empty();
        }
        final var premise = Premise.from(text.orElseThrow());
        return Stream.of(Rule.of(CONVERT, "twin", STEP, code -> CodeBlock.of("null"), premise, premise));
    }
}
