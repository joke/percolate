package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Place;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.Optional;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;

/**
 * Test-only strategy whose texts throw, which percolate asks for after the search: the reason of its refusal for
 * {@code examples.failing.Buzz}, and the text of its warning for {@code examples.failing.Hiss}. It is inert for each
 * other type.
 */
public final class LateFailureFixtureStrategy implements RuleStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (ctx.isType(target, "examples.failing.Buzz")) {
            return Stream.of(Refusal.at(this::brokenReason));
        }
        final var text = ctx.typeNamed("java.lang.String");
        return text.isPresent() && ctx.isType(target, "examples.failing.Hiss")
                ? Stream.of(
                        Rule.of(CONVERT, "hiss", STEP, code -> CodeBlock.of("null"), Premise.from(text.orElseThrow()))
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
