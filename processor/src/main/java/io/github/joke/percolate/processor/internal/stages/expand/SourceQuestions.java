package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Port.Selector.BY_TYPE;
import static java.util.stream.Collectors.toUnmodifiableList;

// Asks the strategies one question for each source that the binding of a target declares, so a strategy sees exactly
// one
// source (design D11 of change element-nullness). A target without a declared source gets one question.
@RequiredArgsConstructor
final class SourceQuestions {

    private final PinnedSources pinnedSources;
    private final TargetProducer targetProducer;
    private final ResolveCtx resolveCtx;

    @VisibleForTesting
    List<SourcedSpecs> answersFor(final Value value) {
        final var sources = pinnedSources.of(value);
        if (sources.isEmpty()) {
            return List.of(new SourcedSpecs(null, targetProducer.produce(value, null)));
        }
        return sources.stream()
                .map(source -> new SourcedSpecs(source, specsFor(value, source, sources)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<OperationSpec> specsFor(final Value value, final Value source, final List<Value> sources) {
        return targetProducer.produce(value, source).stream()
                .filter(spec -> !belongsToOther(spec, source, sources))
                .collect(toUnmodifiableList());
    }

    // Whether a different source feeds a port of spec, and source does not. The question for the different source gives
    // the same operation. Here, the port would get an intermediate value that reads the different source at the same
    // cost, and this would be an ambiguity.
    @VisibleForTesting
    boolean belongsToOther(final OperationSpec spec, final Value source, final List<Value> sources) {
        return spec.getPorts().stream()
                .filter(port -> port.getSelector() == BY_TYPE && !port.isSubTarget())
                .filter(port -> !feeds(source, port))
                .anyMatch(port -> sources.stream().anyMatch(other -> feeds(other, port)));
    }

    @VisibleForTesting
    boolean feeds(final Value source, final Port port) {
        return resolveCtx.fits(source.getUse(), port.getUse());
    }
}
