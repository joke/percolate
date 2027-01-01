package io.github.joke.percolate.builtins.violators;

import io.github.joke.percolate.processor.internal.graph.violators.GraphNode;
import io.github.joke.percolate.spi.construction.Construction;

/** Violates: an extension may not touch the engine graph. */
public class ConstructionTouchesGraph implements Construction {
    public GraphNode reach() {
        return new GraphNode();
    }
}
