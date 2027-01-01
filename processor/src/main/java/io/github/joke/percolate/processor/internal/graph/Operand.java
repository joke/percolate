package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.conversion.Premise;
import java.util.Optional;
import lombok.Value;

// How a rule gets one premise: by a goal, or directly from the source or from an ambient input.
@Value
public class Operand {
    Premise premise;
    Optional<GoalNode> goal;
}
