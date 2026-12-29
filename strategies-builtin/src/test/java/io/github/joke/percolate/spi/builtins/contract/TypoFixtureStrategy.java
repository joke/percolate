package io.github.joke.percolate.spi.builtins.contract;

import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;

/** A rule with a defect: its code asks for a premise that it does not have. */
public final class TypoFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var text = ctx.typeElementNamed("java.lang.String");
        if (!ctx.isType(goal.target().getType(), "examples.contract.Typo") || text == null) {
            return Stream.empty();
        }
        final var type = nonNull(text.asType());
        return Stream.of(Rule.of(
                CONVERT,
                "typo",
                STEP,
                code -> code.value("lasst"),
                Premise.from("first", type),
                Premise.from("last", type)));
    }
}
