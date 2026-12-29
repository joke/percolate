package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Extension;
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

// Turns what an extension threw into an error of the method that names the extension. The stack trace says which
// extension it was, also if it threw in code that it gave to the engine. The frame that is nearest to the exception
// decides, so a container is named before the strategy that calls it. What has no frame of an extension is not from an
// extension and goes on unchanged.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ExtensionGuard {

    private final List<Extension> extensions;

    // What work gives, or empty if an extension threw. The task runs on this thread and keeps exactly what the work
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

    // A virtual machine that cannot go on, and what no extension threw, go on. A recursion without an end is a defect
    // of
    // the code that recurses, so it is reported.
    @VisibleForTesting
    void report(final MapperContext ctx, final ResolvedMethod method, final Throwable thrown) {
        final var extension = blamed(thrown).filter(name -> isDefect(thrown)).orElseThrow(() -> rethrow(thrown));
        ctx.report(
                method.getMethod(),
                error(
                                Subjects.of(method.getMethod(), null, null),
                                Signatures.of(method) + ": the extension " + extension + " failed: " + thrown)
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

    // The class of the extension that is nearest to the place of the exception.
    @VisibleForTesting
    Optional<String> blamed(final Throwable failure) {
        return stream(failure.getStackTrace())
                .map(StackTraceElement::getClassName)
                .flatMap(frame -> extensions.stream()
                        .map(extension -> extension.getClass().getName())
                        .filter(name -> frame.equals(name) || frame.startsWith(name + "$")))
                .findFirst();
    }
}
