package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.PortBinding;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.OperationSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

// Binds every port of spec to a feeding source, or declines (design D1 of change target-driven-engine,
// decomposed out of ExpandStage.Driver by decompose-engine-stages): a spec applies only when every one of its
// ports resolves a source through the injected PortSourceResolver; the first port that cannot be sourced means
// the whole producer does not apply. A REQUIRE-miss refusal (design D5 of change decouple-engine-from-strategy-
// semantics) is positioned by the PortSourceResolver.
@RequiredArgsConstructor
final class PortBinder {

    private final PortSourceResolver portSourceResolver;

    // Every port of spec bound to a feeding source, or empty when any port resolves none.
    @VisibleForTesting
    Optional<List<PortBinding>> bind(
            final Value output, final String parentPath, final OperationSpec spec, final @Nullable Value pinnedSource) {
        final var ports = new ArrayList<PortBinding>();
        for (final var port : spec.getPorts()) {
            final var source = portSourceResolver.sourceForPort(output, parentPath, port, pinnedSource, spec);
            if (source == null) {
                return Optional.empty();
            }
            ports.add(new PortBinding(port, source));
        }
        return Optional.of(List.copyOf(ports));
    }
}
