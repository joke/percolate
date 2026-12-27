package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import lombok.Value;

// One DirectiveSink.ignoreTarget or ignoreSource call recorded by a reader: the path that the author leaves out.
@Value
public class IgnoredPath {
    List<String> targetPath;
    Subject subject;
}
