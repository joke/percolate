package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import lombok.Value;

// One DirectiveSink.using call recorded by a reader: the name of the method that gives a target, and the place of the
// declaration.
@Value
public class NamedMethod {
    String name;
    Subject subject;
}
