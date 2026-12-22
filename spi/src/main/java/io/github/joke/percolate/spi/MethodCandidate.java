package io.github.joke.percolate.spi;

import lombok.Value;

@Value
public class MethodCandidate {
    ResolvedMethod method;
    Receiver receiver;
}
