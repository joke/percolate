package io.github.joke.percolate.builtins.contract;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Premise.each;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;

/** A rule with a body whose code is one expression: it tallies the texts of the elements of a list. */
public final class TallyFixtureStrategy implements RuleStrategy {

    private static final String TALLY = "examples.contract.Tally";
    private static final ClassName TALLY_TYPE = ClassName.get("examples.contract", "Tally");

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var source = goal.source().filter(type -> !type.getArguments().isEmpty());
        final var text = ctx.typeNamed("java.lang.String");
        if (!ctx.isType(goal.target(), TALLY) || source.isEmpty() || text.isEmpty()) {
            return Stream.empty();
        }
        final Codegen code = context -> CodeBlock.of(
                "$T.of($L.stream()$Z.map($L))",
                TALLY_TYPE,
                context.value(),
                context.body().lambda());
        return Stream.of(Rule.of(
                EACH,
                "tally",
                STEP,
                code,
                Premise.source(source.orElseThrow()),
                each(source.orElseThrow().argument(0), text.orElseThrow())));
    }
}
