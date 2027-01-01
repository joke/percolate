package io.github.joke.percolate.builtins.violators;

import io.github.joke.percolate.processor.internal.graph.violators.GraphNode;
import io.github.joke.percolate.spi.container.Sequence;

/** Violates: an extension may not touch the engine graph. */
public class SequenceTouchesGraph implements Sequence {
    public GraphNode reach() {
        return new GraphNode();
    }
}
