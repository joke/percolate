package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Value;

// The declarations of one method with all names resolved: the tree of its bindings, and its inputs.
@Value
@AllArgsConstructor
public class MethodTree {
    ResolvedMethod method;
    Binding binding;
    MethodInputs inputs;

    // What the check of the names found that is no error. It is reported only if the mapper is generated.
    List<Diagnostic> warnings;

    public MethodTree(final ResolvedMethod method, final Binding binding, final MethodInputs inputs) {
        this(method, binding, inputs, List.of());
    }
}
