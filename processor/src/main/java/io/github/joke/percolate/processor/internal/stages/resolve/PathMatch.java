package io.github.joke.percolate.processor.internal.stages.resolve;

import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.IntStream.range;

// Whether source paths name the same properties. A path starts with the name of a parameter as it is. Each later
// segment is compared without its case, and can be written as the name of the getter.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class PathMatch {

    private final SourceData data;

    // Whether two paths agree as far as the shorter one goes.
    @VisibleForTesting
    boolean isSameStart(final List<String> first, final List<String> second) {
        return first.get(0).equals(second.get(0))
                && range(1, Math.min(first.size(), second.size()))
                        .allMatch(index -> isSameName(first.get(index), second.get(index)));
    }

    @VisibleForTesting
    boolean isSamePath(final List<String> first, final List<String> second) {
        return first.size() == second.size() && isSameStart(first, second);
    }

    // Whether the path has all segments of the start.
    @VisibleForTesting
    boolean startsWith(final List<String> path, final List<String> start) {
        return start.size() <= path.size() && isSameStart(path, start);
    }

    @VisibleForTesting
    boolean isSameName(final String first, final String second) {
        return first.equalsIgnoreCase(second) || isGetterOf(first, second) || isGetterOf(second, first);
    }

    // The letter after the prefix is a capital one, so issue is no getter of sue.
    @VisibleForTesting
    boolean isGetterOf(final String getter, final String name) {
        return Stream.of("get", "is")
                .anyMatch(prefix -> data.isGetter(getter, prefix)
                        && getter.substring(prefix.length()).equalsIgnoreCase(name));
    }
}
