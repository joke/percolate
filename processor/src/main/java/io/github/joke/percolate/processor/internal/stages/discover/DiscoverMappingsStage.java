package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.DirectiveReader;
import io.github.joke.percolate.spi.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// Runs every DirectiveReader on the processor path against each abstract mapper method (design D7 of change
// decouple-engine-from-strategy-semantics): the processor itself reads no mapping annotation — a reader
// translates the annotations it owns into DirectiveSinkImpl calls, and this stage assembles what they declared
// into the per-method MethodDirectives (consumed by ValidateNoDuplicateTargetsStage and
// io.github.joke.percolate.processor.internal.stages.validate.ValidateSourceParametersStage and the expansion).
//
// What a reader rejects is reported here, verbatim and unconditionally — a malformed declaration is wrong
// whether or not anything ever demands the path it names, so it cannot ride the candidate-refusal rail.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DiscoverMappingsStage implements Stage {

    private final List<DirectiveReader> readers;

    @Override
    public void run(final MapperContext ctx) {
        final var shape = ctx.getShape();
        if (shape == null) {
            return;
        }
        final var methodDirectives = shape.getAbstractMethods().stream()
                .map(method -> readMethod(method, ctx))
                .collect(toUnmodifiableList());
        ctx.setMethodDirectives(methodDirectives);
    }

    @VisibleForTesting
    MethodDirectives readMethod(final ResolvedMethod method, final MapperContext ctx) {
        final var sink = new DirectiveSinkImpl();
        readers.forEach(reader -> reader.read(method.getMethod(), sink));
        sink.getRejections().forEach(rejection -> ctx.report(method.getMethod(), rejection));
        return new MethodDirectives(
                method,
                sink.getBinds(),
                sink.getInputsByTarget(),
                sink.getScopeInputOverrides(),
                sink.getIgnoredTargets(),
                sink.getMethods(),
                sink.getBranches(),
                sink.getFills(),
                sink.getIgnoredSources());
    }
}
