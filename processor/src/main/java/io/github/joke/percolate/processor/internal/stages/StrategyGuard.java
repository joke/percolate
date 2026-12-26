package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.util.Arrays.stream;
import static java.util.concurrent.CompletableFuture.supplyAsync;

// Turns an exception of a strategy into an error of the method that names the strategy. The stack trace says which
// strategy it was, also if the strategy threw in code that it gave to the engine. An exception without a frame of a
// strategy is not one of a strategy and goes on.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class StrategyGuard {

    private final List<ExpansionStrategy> strategies;

    // What work gives, or empty if a strategy threw.
    public <T> Optional<T> guard(final MapperContext ctx, final ResolvedMethod method, final Supplier<T> work) {
        // Runs on this thread. The future keeps what the work threw, whatever it is.
        final var outcome = supplyAsync(work, Runnable::run);
        final var failure = outcome.handle(
                        (value, thrown) -> Optional.ofNullable(thrown).map(Throwable::getCause))
                .join();
        failure.ifPresent(thrown -> report(ctx, method, thrown));
        return failure.isPresent() ? Optional.empty() : Optional.of(outcome.join());
    }

    // An error of the virtual machine, and an exception that no strategy threw, go on.
    @VisibleForTesting
    void report(final MapperContext ctx, final ResolvedMethod method, final Throwable thrown) {
        final var strategy = blamed(thrown)
                .filter(name -> thrown instanceof RuntimeException)
                .orElseThrow(() -> rethrow(thrown));
        ctx.report(
                method.getMethod(),
                error(
                                Subjects.of(method.getMethod(), null, null),
                                Signatures.of(method) + ": the strategy " + strategy + " failed: " + thrown)
                        .asPermanent());
    }

    @SneakyThrows
    @VisibleForTesting
    RuntimeException rethrow(final Throwable thrown) {
        throw thrown;
    }

    // The class of the strategy that is nearest to the place of the exception.
    @VisibleForTesting
    Optional<String> blamed(final Throwable failure) {
        return stream(failure.getStackTrace())
                .map(StackTraceElement::getClassName)
                .flatMap(frame -> strategies.stream()
                        .map(strategy -> strategy.getClass().getName())
                        .filter(name -> frame.equals(name) || frame.startsWith(name + "$")))
                .findFirst();
    }
}
