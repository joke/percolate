package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Place;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import java.util.Optional;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;

/**
 * Test-only strategy whose texts throw, which percolate asks for after the search: the reason of its refusal for
 * {@code examples.failing.Buzz}, and the text of its warning for {@code examples.failing.Hiss}. It is inert for each
 * other type.
 */
public final class LateFailureFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().getType();
        if (ctx.isType(target, "examples.failing.Buzz")) {
            return Stream.of(Refusal.at(this::brokenReason));
        }
        final var text = ctx.typeElementNamed("java.lang.String");
        return text != null && ctx.isType(target, "examples.failing.Hiss")
                ? Stream.of(Rule.of(
                                CONVERT,
                                "hiss",
                                STEP,
                                inputs -> CodeBlock.of("null"),
                                Premise.from(nonNull(text.asType())))
                        .warning(this::brokenWarning))
                : Stream.empty();
    }

    @VisibleForTesting
    Optional<String> brokenReason(final Place place) {
        return Optional.of(broken("broken reason"));
    }

    @VisibleForTesting
    String brokenWarning(final Place place) {
        return broken("broken warning");
    }

    @VisibleForTesting
    String broken(final String message) {
        return Optional.<String>empty().orElseThrow(() -> new IllegalStateException(message));
    }
}
