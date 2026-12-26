package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.util.Arrays.stream;
import static java.util.Objects.requireNonNull;

// Turns what a strategy threw into an error of the method that names the strategy. The stack trace says which
// strategy it was, also if the strategy threw in code that it gave to the engine. What has no frame of a strategy is
// not from a strategy and goes on unchanged.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class StrategyGuard {

    private final List<ExpansionStrategy> strategies;

    // What work gives, or empty if a strategy threw. The task runs on this thread and keeps exactly what the work
    // threw.
    @SneakyThrows(InterruptedException.class) // the task has run, so get does not wait
    public <T> Optional<T> guard(final MapperContext ctx, final ResolvedMethod method, final Supplier<T> work) {
        final var task = new FutureTask<T>(work::get);
        task.run();
        try {
            return Optional.of(task.get());
        } catch (final ExecutionException e) {
            report(ctx, method, requireNonNull(e.getCause()));
            return Optional.empty();
        }
    }

    // A virtual machine that cannot go on, and what no strategy threw, go on. A recursion without an end is a defect of
    // the code that recurses, so it is reported.
    @VisibleForTesting
    void report(final MapperContext ctx, final ResolvedMethod method, final Throwable thrown) {
        final var strategy = blamed(thrown).filter(name -> isDefect(thrown)).orElseThrow(() -> rethrow(thrown));
        ctx.report(
                method.getMethod(),
                error(
                                Subjects.of(method.getMethod(), null, null),
                                Signatures.of(method) + ": the strategy " + strategy + " failed: " + thrown)
                        .asPermanent());
    }

    @VisibleForTesting
    boolean isDefect(final Throwable thrown) {
        return !(thrown instanceof VirtualMachineError) || thrown instanceof StackOverflowError;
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
