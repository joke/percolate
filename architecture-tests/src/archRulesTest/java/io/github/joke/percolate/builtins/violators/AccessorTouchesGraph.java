package io.github.joke.percolate.builtins.violators;

import io.github.joke.percolate.processor.internal.graph.violators.GraphNode;
import io.github.joke.percolate.spi.accessor.Accessor;

/** Violates: an extension may not touch the engine graph. */
public class AccessorTouchesGraph implements Accessor {
    public GraphNode reach() {
        return new GraphNode();
    }
}
