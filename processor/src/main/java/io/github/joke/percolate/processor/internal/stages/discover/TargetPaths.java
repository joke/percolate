package io.github.joke.percolate.processor.internal.stages.discover;

import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// How the target paths of two declarations relate, and how a path is named in an error.
@NoArgsConstructor(onConstructor_ = @Inject)
class TargetPaths {

    // Whether the path has all segments of the start.
    @VisibleForTesting
    boolean startsWith(final List<String> path, final List<String> start) {
        return start.size() <= path.size() && path.subList(0, start.size()).equals(start);
    }

    // Whether two targets are equal or one contains the other.
    @VisibleForTesting
    boolean overlap(final List<String> first, final List<String> second) {
        return startsWith(first, second) || startsWith(second, first);
    }

    @VisibleForTesting
    List<String> below(final String first, final List<String> path) {
        return concat(Stream.of(first), path.stream()).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<String> argument(final List<String> target) {
        return concat(target.stream(), Stream.of(ARGUMENT)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    String described(final List<String> target) {
        return target.isEmpty() ? "the return value" : "'" + join(".", target) + "'";
    }
}
