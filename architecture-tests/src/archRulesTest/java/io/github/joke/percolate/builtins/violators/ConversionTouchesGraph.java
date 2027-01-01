package io.github.joke.percolate.builtins.violators;

import io.github.joke.percolate.processor.internal.graph.violators.GraphNode;
import io.github.joke.percolate.spi.conversion.Conversion;

/** Violates: an extension may not touch the engine graph. */
public class ConversionTouchesGraph implements Conversion {
    public GraphNode reach() {
        return new GraphNode();
    }
}
