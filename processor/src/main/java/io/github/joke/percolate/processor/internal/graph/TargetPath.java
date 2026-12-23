package io.github.joke.percolate.processor.internal.graph;

import java.util.List;
import lombok.Value;

import static io.github.joke.percolate.spi.Port.ARGUMENT;
import static java.lang.String.join;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;

@Value
public class TargetPath {
    List<String> segments;

    public static TargetPath of(final String segment) {
        if (segment == null || segment.isEmpty()) {
            return new TargetPath(List.of());
        }
        return new TargetPath(List.of(segment));
    }

    // The path that the author wrote: the argument of a target is internal, so it has the path of its target.
    public TargetPath declared() {
        return new TargetPath(segments.stream().filter(not(ARGUMENT::equals)).collect(toUnmodifiableList()));
    }

    public boolean isArgument() {
        return !segments.isEmpty() && ARGUMENT.equals(segments.get(segments.size() - 1));
    }

    // The last segment of the declared path, or the empty string for the return value.
    public String lastSegment() {
        final var names = declared().segments;
        return names.isEmpty() ? "" : names.get(names.size() - 1);
    }

    @Override
    public String toString() {
        return join(".", segments);
    }
}
