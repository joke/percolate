package io.github.joke.percolate.spi.builtins.contract;

import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;

/** Rules with a defect: the code of each one asks for a premise that it does not have. */
public final class TypoFixtureStrategy implements RuleStrategy {

    private static final Map<String, Codegen> DEFECTS = Map.of(
            "examples.contract.Typo", code -> code.value("lasst"),
            "examples.contract.Pick", CodeContext::value,
            "examples.contract.Lone", code -> code.body().lambda());

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var text = ctx.typeElementNamed("java.lang.String");
        if (text == null) {
            return Stream.empty();
        }
        final var type = nonNull(text.asType());
        return DEFECTS.entrySet().stream()
                .filter(defect -> ctx.isType(goal.target().getType(), defect.getKey()))
                .map(defect -> Rule.of(
                        CONVERT,
                        "typo",
                        STEP,
                        defect.getValue(),
                        Premise.from("first", type),
                        Premise.from("last", type)));
    }
}
