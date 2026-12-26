package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.Optional;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;

/**
 * Test-only strategy with a defect: it throws in its question for {@code examples.failing.Boom}, and in its code for
 * {@code examples.failing.Fizz}. It is inert for each other type.
 */
public final class FailingFixtureStrategy implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().getType();
        if (ctx.isType(target, "examples.failing.Boom")) {
            throw new IllegalStateException("broken question");
        }
        final var text = ctx.typeElementNamed("java.lang.String");
        if (text == null || !ctx.isType(target, "examples.failing.Fizz")) {
            return Stream.empty();
        }
        return Stream.of(Rule.of(
                CONVERT,
                "fizz",
                STEP,
                inputs -> Optional.<CodeBlock>empty()
                        .orElseThrow(() -> new IllegalStateException("broken code " + CodeBlock.of("x"))),
                Premise.from(nonNull(text.asType()))));
    }
}
