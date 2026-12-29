package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import lombok.Value;

// One step of a read: the code that reads from a present value, and the rule of the kind PRESENT that does it only for
// a present value, if the value can be absent.
@Value
public class Access {
    Rule read;
    Optional<Rule> guard;
    TypeUse result;
}
