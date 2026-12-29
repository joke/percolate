package io.github.joke.percolate.spi.builtins.violators;

import io.github.joke.percolate.processor.internal.graph.violators.GraphNode;
import io.github.joke.percolate.spi.TextForm;

/** Violates: an extension may not touch the engine graph. */
public class TextFormTouchesGraph implements TextForm {
    public GraphNode reach() {
        return new GraphNode();
    }
}
