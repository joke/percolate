package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Value;

// One DirectiveSink.bindAll call recorded by a reader, or one that a reverse derives: the open properties of a target
// get the equally named ones of a
// source, and optionally else those of a second object below it. It is no Bind, because it names no property of the
// target.
@Value
@AllArgsConstructor
public class Fill {
    List<String> targetPath;
    List<String> sourcePath;
    // Empty without a second object.
    List<String> overPath;
    Subject subject;

    // Whether a reverse derives it, so that the author did not write it and it can supply nothing without an error.
    boolean derived;

    // The properties that a derived one does not supply, because the first method filled them in a different way.
    Set<String> excluded;

    public Fill(
            final List<String> targetPath,
            final List<String> sourcePath,
            final List<String> overPath,
            final Subject subject) {
        this(targetPath, sourcePath, overPath, subject, false, Set.of());
    }
}
