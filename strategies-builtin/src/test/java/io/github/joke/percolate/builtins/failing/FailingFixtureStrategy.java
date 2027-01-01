package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.Optional;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;

/**
 * Test-only strategy with a defect: it throws in its question for {@code examples.failing.Boom}, and in its code for
 * {@code examples.failing.Fizz}. It is inert for each other type.
 */
public final class FailingFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (ctx.isType(target, "examples.failing.Boom")) {
            throw new IllegalStateException("broken question");
        }
        final var text = ctx.typeNamed("java.lang.String");
        if (text.isEmpty() || !ctx.isType(target, "examples.failing.Fizz")) {
            return Stream.empty();
        }
        return Stream.of(Rule.of(
                CONVERT,
                "fizz",
                STEP,
                code -> Optional.<CodeBlock>empty()
                        .orElseThrow(() -> new IllegalStateException("broken code " + CodeBlock.of("x"))),
                Premise.from(text.orElseThrow())));
    }
}
