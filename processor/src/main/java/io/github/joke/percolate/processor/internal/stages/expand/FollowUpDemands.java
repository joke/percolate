package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.Value;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.ExtractedPlan.extract;
import static java.util.stream.Collectors.toUnmodifiableList;

// The demands that a landed operation raises: its port sources at once, and the element that it maps only after
// these are reachable (design D13 of change element-nullness). An operation without a source is in no plan, so its
// element scope is never needed. Without this rule a nullable container gets its elements two times, directly and
// in its null-safe mapping, and the graph doubles with each level of the nesting.
@RequiredArgsConstructor
final class FollowUpDemands {

    private final MapperGraph graph;
    private final Set<Operation> waiting = new LinkedHashSet<>();

    // The demands that operation raises now. If it maps an element, it waits for .release().
    @VisibleForTesting
    List<Value> of(final Operation operation) {
        if (graph.elementResultOf(operation).isPresent()) {
            waiting.add(operation);
        }
        return graph.portSourcesOf(operation).collect(toUnmodifiableList());
    }

    // The elements of the waiting operations whose sources are reachable now. Each operation is released one time.
    @VisibleForTesting
    List<Value> release() {
        if (waiting.isEmpty()) {
            return List.of();
        }
        final var plan = extract(graph);
        final var ready = waiting.stream()
                .filter(operation -> graph.portSourcesOf(operation).allMatch(plan::reachable))
                .collect(toUnmodifiableList());
        ready.forEach(waiting::remove);
        return ready.stream()
                .map(graph::elementResultOf)
                .flatMap(Optional::stream)
                .collect(toUnmodifiableList());
    }
}
