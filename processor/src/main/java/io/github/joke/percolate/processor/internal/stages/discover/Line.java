package io.github.joke.percolate.processor.internal.stages.discover;

import java.util.List;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

// One binding of the first method: its target, and its source, which stands at the argument of a default.
@Value
class Line {
    List<String> target;
    List<String> source;

    // Whether the source is the parameter or below it.
    @VisibleForTesting
    boolean startsAt(final String parameter) {
        return !source.isEmpty() && source.get(0).equals(parameter);
    }
}
