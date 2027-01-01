package io.github.joke.percolate.builtins.violators;

import io.github.joke.percolate.processor.internal.graph.violators.GraphNode;
import io.github.joke.percolate.spi.directive.DirectiveReader;

/** Violates: an extension may not touch the engine graph. */
public class DirectiveReaderTouchesGraph implements DirectiveReader {
    public GraphNode reach() {
        return new GraphNode();
    }
}
