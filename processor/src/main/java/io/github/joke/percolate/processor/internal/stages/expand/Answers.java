package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.RuleStrategy;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Stream.concat;

// The answers to a goal. A conversion and a strategy for rules answer the same question, and only this place knows both
// roles.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class Answers {

    private final List<Conversion> conversions;
    private final List<RuleStrategy> strategies;

    // Each answer, with the class of the extension that gives it: those of the conversions first.
    @VisibleForTesting
    Stream<Given> of(final Goal goal, final ResolveCtx ctx) {
        final var converted = conversions.stream()
                .flatMap(conversion ->
                        conversion.conversions(goal, ctx).map(answer -> new Given(conversion.getClass(), answer)));
        final var ruled = strategies.stream()
                .flatMap(strategy -> strategy.rules(goal, ctx).map(answer -> new Given(strategy.getClass(), answer)));
        return concat(converted, ruled);
    }

    // An answer with the class of the extension that gives it.
    @Value
    static class Given {
        Class<? extends Extension> extension;
        Answer answer;
    }
}
