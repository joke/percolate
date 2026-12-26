package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.ResolvedMethod;
import lombok.Value;

// The declarations of one method with all names resolved: the tree of its bindings, and its inputs.
@Value
public class MethodTree {
    ResolvedMethod method;
    Binding binding;
    MethodInputs inputs;
}
