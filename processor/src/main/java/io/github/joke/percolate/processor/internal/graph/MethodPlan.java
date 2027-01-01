package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import lombok.Value;

// The answer of the search for one mapper method.
@Value
public class MethodPlan {

    ResolvedMethod method;
    Binding binding;
    MethodInputs inputs;
    GoalNode root;

    // The method as an error names it.
    public String signature() {
        return Signatures.of(method);
    }
}
