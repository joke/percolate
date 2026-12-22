package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.declaration.UsedTypeDescriptor;
import io.github.joke.percolate.processor.declaration.UsedTypeReader;
import jakarta.inject.Inject;
import java.util.ArrayDeque;
import java.util.List;
import javax.lang.model.element.TypeElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jgrapht.alg.cycle.CycleDetector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;

import static java.util.stream.Collectors.toUnmodifiableList;

// Finds the uses cycle a mapper is part of. A cycle that does not contain the mapper is reported when the processor
// reaches the mappers in it.
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class UsedTypeCycleFinder {

    private final UsedTypeReader reader;

    // The names of the mappers in the cycles through mapperType, sorted; empty when there is none.
    @VisibleForTesting
    List<String> cycleThrough(final String mapperName, final TypeElement mapperType) {
        final var graph = new DefaultDirectedGraph<String, DefaultEdge>(DefaultEdge.class);
        final var pending = new ArrayDeque<UsedTypeDescriptor>();
        graph.addVertex(mapperName);
        reader.declared(mapperType).forEach(used -> pending.add(link(graph, mapperName, used)));
        final var visited = new ArrayDeque<String>(List.of(mapperName));
        while (!pending.isEmpty()) {
            final var next = pending.remove();
            final var element = next.getElement();
            if (element == null || visited.contains(next.getName())) {
                continue;
            }
            visited.add(next.getName());
            reader.declared(element).forEach(used -> pending.add(link(graph, next.getName(), used)));
        }
        return new CycleDetector<>(graph)
                .findCyclesContainingVertex(mapperName).stream().sorted().collect(toUnmodifiableList());
    }

    @VisibleForTesting
    UsedTypeDescriptor link(
            final DefaultDirectedGraph<String, DefaultEdge> graph, final String from, final UsedTypeDescriptor used) {
        graph.addVertex(used.getName());
        graph.addEdge(from, used.getName());
        return used;
    }
}
