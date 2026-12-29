package io.github.joke.percolate.spi.builtins.contract;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;

/** A rule with a defect: two premises have one name. */
public final class TwinNameFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var text = ctx.typeElementNamed("java.lang.String");
        if (!ctx.isType(goal.target().getType(), "examples.contract.Twin") || text == null) {
            return Stream.empty();
        }
        final var premise = Premise.from(nonNull(text.asType()));
        return Stream.of(Rule.of(CONVERT, "twin", STEP, code -> CodeBlock.of("null"), premise, premise));
    }
}
