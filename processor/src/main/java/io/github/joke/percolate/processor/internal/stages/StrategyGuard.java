package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;

// Turns an exception of a strategy into an error of the method that names the strategy. The stack trace says which
// strategy it was, also if the strategy threw in code that it gave to the engine. An exception without a frame of a
// strategy is not one of a strategy and goes on.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class StrategyGuard {

    private final List<ExpansionStrategy> strategies;

    // What work gives, or empty if a strategy threw.
    public <T> Optional<T> guard(final MapperContext ctx, final ResolvedMethod method, final Supplier<T> work) {
        try {
            return Optional.of(work.get());
        } catch (final RuntimeException failure) {
            final var strategy = blamed(failure).orElseThrow(() -> failure);
            ctx.report(
                    method.getMethod(),
                    error(
                                    Subjects.of(method.getMethod(), null, null),
                                    Signatures.of(method) + ": the strategy " + strategy + " failed: " + failure)
                            .asPermanent());
            return Optional.empty();
        }
    }

    // The class of the strategy that is nearest to the place of the exception.
    @VisibleForTesting
    Optional<String> blamed(final Throwable failure) {
        return Arrays.stream(failure.getStackTrace())
                .map(StackTraceElement::getClassName)
                .flatMap(frame -> strategies.stream()
                        .map(strategy -> strategy.getClass().getName())
                        .filter(name -> frame.equals(name) || frame.startsWith(name + "$")))
                .findFirst();
    }
}
