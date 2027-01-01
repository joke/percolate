package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.processor.internal.stages.MapperStopped;
import io.github.joke.percolate.processor.model.CallableDeclarations;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The one way to ask the readers. A reader that throws is an error that names it. The declarations are then
// incomplete, so the work for the mapper stops.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class GuardedReaders {

    private final List<DirectiveReader> readers;
    private final ExtensionGuard guard;

    // What all readers declare for method.
    @VisibleForTesting
    DirectiveSinkImpl read(final MapperContext ctx, final ResolvedMethod method) {
        final var sink = new DirectiveSinkImpl();
        return guard.guard(ctx, method, () -> ask(sink, reader -> reader.readMethod(method.getMethod(), sink)))
                .orElseThrow(MapperStopped::new);
    }

    // What all readers declare about a method that percolate generates or can call. Each method is asked one time.
    @VisibleForTesting
    CallableDeclarations callable(final MapperContext ctx, final ResolvedMethod method) {
        return ctx.callableDeclarations(method.getMethod(), element -> readCallable(ctx, method));
    }

    @VisibleForTesting
    CallableDeclarations readCallable(final MapperContext ctx, final ResolvedMethod method) {
        final var sink = new CallableSinkImpl();
        return guard.guard(ctx, method, () -> ask(sink, reader -> reader.readCallable(method.getMethod(), sink)))
                .orElseThrow(MapperStopped::new)
                .declarations();
    }

    // What all readers declare for the type of the mapper.
    @VisibleForTesting
    DirectiveSinkImpl readMapper(final MapperContext ctx) {
        final var sink = new DirectiveSinkImpl();
        return guard.guard(ctx, () -> ask(sink, reader -> reader.readMapper(ctx.getMapperType(), sink)))
                .orElseThrow(MapperStopped::new);
    }

    @VisibleForTesting
    <S> S ask(final S sink, final Consumer<DirectiveReader> question) {
        readers.forEach(question);
        return sink;
    }
}
