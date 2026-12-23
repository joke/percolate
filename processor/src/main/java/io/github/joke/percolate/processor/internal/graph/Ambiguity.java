package io.github.joke.percolate.processor.internal.graph;

import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// A Value of the selected plan with more than one producer of the lowest cost (design D5 of change
// select-by-cost-only). The producers are in the deterministic order of the graph.
@Getter
@RequiredArgsConstructor
public final class Ambiguity {
    private final Value value;
    private final List<Operation> producers;
}
