package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.StepOrigin;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.Arrays.stream;
import static java.util.Comparator.comparingInt;
import static java.util.Objects.requireNonNull;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Stream.concat;

// Turns what an extension threw into an error of the method that names the extension. An error of the code of a step
// carries the extension that gave the step. For each other one, the stack trace says which extension it was, also if it
// threw in code that it gave to the engine or inherits from a superclass. The frame that
// is nearest to the exception decides, so a container is named before the strategy that calls it. What has no frame of
// an extension is not from an extension and goes on unchanged.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ExtensionGuard {

    private final List<Extension> extensions;

    // What work for method gives, or empty if an extension threw.
    public <T> Optional<T> guard(final MapperContext ctx, final ResolvedMethod method, final Supplier<T> work) {
        return attempt(work, thrown -> report(ctx, method, thrown));
    }

    // The same for work for the mapper type itself.
    public <T> Optional<T> guard(final MapperContext ctx, final Supplier<T> work) {
        return attempt(work, thrown -> report(ctx, thrown));
    }

    // The task runs on this thread and keeps exactly what the work threw.
    @SneakyThrows(InterruptedException.class) // the task has run, so get does not wait
    public <T> Optional<T> attempt(final Supplier<T> work, final Consumer<Throwable> failed) {
        final var task = new FutureTask<T>(work::get);
        task.run();
        try {
            return Optional.of(task.get());
        } catch (final ExecutionException e) {
            failed.accept(requireNonNull(e.getCause()));
            return Optional.empty();
        }
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final ResolvedMethod method, final Throwable thrown) {
        final var failure = failure(thrown);
        ctx.report(
                method.getMethod(),
                error(Subjects.of(method.getMethod(), null, null), Signatures.of(method) + ": " + failure)
                        .asPermanent());
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final Throwable thrown) {
        ctx.report(error(none(), failure(thrown)).asPermanent());
    }

    // Names the extension that threw. A virtual machine that cannot go on, and what no extension threw, go on. A
    // recursion without an end is a defect of the code that recurses, so it is reported.
    @VisibleForTesting
    String failure(final Throwable thrown) {
        return failure(origin(thrown).or(() -> blamed(thrown)).orElseThrow(() -> rethrow(thrown)), thrown);
    }

    // The same for an extension that is known.
    public String failure(final String extension, final Throwable thrown) {
        if (!isDefect(thrown)) {
            throw rethrow(thrown);
        }
        return "the extension " + extension + " failed: " + thrown;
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

    // The extension that the error names as its origin.
    @VisibleForTesting
    Optional<String> origin(final Throwable failure) {
        return Optional.ofNullable(failure.getCause())
                .filter(StepOrigin.class::isInstance)
                .map(cause -> ((StepOrigin) cause).getExtension().getName());
    }

    // The class of the extension that is nearest to the place of the exception.
    @VisibleForTesting
    Optional<String> blamed(final Throwable failure) {
        return stream(failure.getStackTrace())
                .map(StackTraceElement::getClassName)
                .flatMap(frame -> owner(frame).stream())
                .findFirst();
    }

    // The extension whose code is in the class of frame: the registered class itself, else each one that inherits the
    // code from it. A stack trace does not say which of several heirs was asked, so all are named.
    @VisibleForTesting
    Optional<String> owner(final String frame) {
        return registered(frame).or(() -> heirs(frame));
    }

    // The longest name wins, so a nested extension is named and not the one that contains it.
    @VisibleForTesting
    Optional<String> registered(final String frame) {
        return extensions.stream()
                .map(extension -> extension.getClass().getName())
                .filter(name -> isCodeOf(frame, name))
                .max(comparingInt(String::length));
    }

    @VisibleForTesting
    Optional<String> heirs(final String frame) {
        final var names = extensions.stream()
                .filter(extension -> inherited(extension.getClass()).anyMatch(name -> isCodeOf(frame, name)))
                .map(extension -> extension.getClass().getName())
                .collect(joining(" or "));
        return Optional.of(names).filter(not(String::isEmpty));
    }

    // The names of the superclasses of type that have a role.
    @VisibleForTesting
    Stream<String> inherited(final Class<?> type) {
        return Optional.ofNullable(type.getSuperclass()).filter(Extension.class::isAssignableFrom).stream()
                .flatMap(parent -> concat(Stream.of(parent.getName()), inherited(parent)));
    }

    // Also the code of a class that is nested in the class.
    @VisibleForTesting
    boolean isCodeOf(final String frame, final String name) {
        return frame.equals(name) || frame.startsWith(name + "$");
    }
}
