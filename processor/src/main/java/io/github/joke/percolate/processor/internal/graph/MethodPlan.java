package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.ResolvedMethod;
import java.util.stream.Collectors;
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
        return method.getMethod().getSimpleName()
                + method.getParameterTypes().stream().map(Object::toString).collect(Collectors.joining(",", "(", ")"));
    }
}
