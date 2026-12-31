package io.github.joke.percolate.processor.internal.stages.resolve;

import jakarta.inject.Inject;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Collections.disjoint;
import static java.util.stream.IntStream.range;

// Whether source paths name the same properties (design D3 of change compare-read-members). A path starts with the name
// of a parameter as it is. Two later segments are one property if they read the same member, or if their names are
// equal
// without their case. It asks no accessor: the paths are resolved before.
@NoArgsConstructor(onConstructor_ = @Inject)
public class PathMatch {

    // Whether two paths agree as far as the shorter one goes.
    @VisibleForTesting
    boolean isSameStart(final SourcePath first, final SourcePath second) {
        final var firstSegments = first.getSegments();
        final var secondSegments = second.getSegments();
        return firstSegments.get(0).getName().equals(secondSegments.get(0).getName())
                && range(1, Math.min(firstSegments.size(), secondSegments.size()))
                        .allMatch(index -> isSameSegment(firstSegments.get(index), secondSegments.get(index)));
    }

    @VisibleForTesting
    boolean isSamePath(final SourcePath first, final SourcePath second) {
        return first.getSegments().size() == second.getSegments().size() && isSameStart(first, second);
    }

    // Whether the path has all segments of the start.
    @VisibleForTesting
    boolean startsWith(final SourcePath path, final SourcePath start) {
        return start.getSegments().size() <= path.getSegments().size() && isSameStart(path, start);
    }

    // One common member is enough, because a segment can read more than one.
    @VisibleForTesting
    boolean isSameSegment(final SourcePath.Segment first, final SourcePath.Segment second) {
        return first.getName().equalsIgnoreCase(second.getName()) || !disjoint(first.getMembers(), second.getMembers());
    }
}
