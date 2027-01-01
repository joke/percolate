package io.github.joke.percolate.spi.method;

import java.util.List;
import lombok.Value;

/** A method that the generated class can call, with its parameters in the order of the declaration. */
@Value
public class MethodCandidate {
    ResolvedMethod method;
    Receiver receiver;
    List<CallParameter> parameters;
}
