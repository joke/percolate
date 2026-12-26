package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import lombok.Value;

// One DirectiveSink.unset call recorded by a reader: the property that the author leaves to the default of its class.
@Value
public class UnsetPath {
    List<String> targetPath;
    Subject subject;
}
