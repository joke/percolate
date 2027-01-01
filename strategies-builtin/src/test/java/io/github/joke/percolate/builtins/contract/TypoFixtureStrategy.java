package io.github.joke.percolate.builtins.contract;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;

/** Rules with a defect: the code of each one asks for a premise that it does not have. */
public final class TypoFixtureStrategy implements RuleStrategy {

    private static final Map<String, Codegen> DEFECTS = Map.of(
            "examples.contract.Typo", code -> code.value("lasst"),
            "examples.contract.Pick", CodeContext::value,
            "examples.contract.Lone", code -> code.body().lambda());

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var text = ctx.typeNamed("java.lang.String");
        if (text.isEmpty()) {
            return Stream.empty();
        }
        final var type = text.orElseThrow();
        return DEFECTS.entrySet().stream()
                .filter(defect -> ctx.isType(goal.target(), defect.getKey()))
                .map(defect -> Rule.of(
                        CONVERT,
                        "typo",
                        STEP,
                        defect.getValue(),
                        Premise.from("first", type),
                        Premise.from("last", type)));
    }
}
