package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import jakarta.inject.Inject;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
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
                .flatMap(conversion -> given(conversion.getClass(), () -> conversion.conversions(goal, ctx)));
        final var ruled =
                strategies.stream().flatMap(strategy -> given(strategy.getClass(), () -> strategy.rules(goal, ctx)));
        return concat(converted, ruled);
    }

    // The answers of one extension. If it asks for the form of a type that has two, percolate refuses the goal for it,
    // and it gives nothing else. The answers are collected here, because the extension can ask while they are read.
    @VisibleForTesting
    Stream<Given> given(final Class<? extends Extension> extension, final Supplier<Stream<? extends Answer>> asked) {
        try {
            return asked.get().map(answer -> new Given(extension, answer)).collect(toUnmodifiableList()).stream();
        } catch (final TwoTextFormsException refused) {
            return Stream.of(new Given(extension, refused.getRefusal()));
        }
    }

    // An answer with the class of the extension that gives it.
    @Value
    static class Given {
        Class<? extends Extension> extension;
        Answer answer;
    }
}
