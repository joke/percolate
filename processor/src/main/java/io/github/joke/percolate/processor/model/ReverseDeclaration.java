package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import java.util.Optional;
import lombok.Value;

// One DirectiveSink.reverse call recorded by a reader: the name of the first method, if the author wrote one, and the
// place of the declaration.
@Value
public class ReverseDeclaration {
    Optional<String> method;
    Subject subject;
}
