package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Value;

// One DirectiveSink.ignoreTarget or ignoreSource call recorded by a reader: the path that the author leaves out.
@Value
@AllArgsConstructor
public class IgnoredPath {
    List<String> path;
    Subject subject;

    // Whether a reverse derives it: it is never wrong, because the author did not write it.
    boolean lenient;

    public IgnoredPath(final List<String> path, final Subject subject) {
        this(path, subject, false);
    }
}
