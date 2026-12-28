package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// The derived ignored sources. What the first method did not take from its source, the reverse finds in its own
// source and does not need: the target of a constant, of a value of an ambient parameter, and of an @Ignore.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class IgnoreReversal {

    private final TargetPaths paths;

    @VisibleForTesting
    void reverse(final Reversed reversed, final List<Line> lines, final Derived derived) {
        final var unsupplied =
                lines.stream().filter(line -> isUnsupplied(reversed, line)).map(Line::getTarget);
        final var ignored = reversed.getFirst().getIgnoredTargets().stream().map(IgnoredPath::getPath);
        final var read = read(reversed, lines);
        concat(unsupplied, ignored)
                .flatMap(target -> withParents(target, read))
                .distinct()
                .forEach(target -> derived.getIgnored()
                        .add(new IgnoredPath(
                                paths.below(reversed.getOwnSource(), target), reversed.getSubject(), true)));
    }

    // Whether the line has a constant, or a value of an ambient parameter.
    @VisibleForTesting
    boolean isUnsupplied(final Reversed reversed, final Line line) {
        return line.getSource().isEmpty()
                || reversed.getAmbient().contains(line.getSource().get(0));
    }

    // The targets of the first method that take a value from its parameter.
    @VisibleForTesting
    List<List<String>> read(final Reversed reversed, final List<Line> lines) {
        return concat(
                        lines.stream()
                                .filter(line -> line.startsAt(reversed.getFirstSource()))
                                .map(Line::getTarget),
                        reversed.getFirst().getFills().stream().map(Fill::getTargetPath))
                .collect(toUnmodifiableList());
    }

    // The target, and each object that contains it and has no part with a value from the parameter: nothing of such an
    // object is lost.
    @VisibleForTesting
    Stream<List<String>> withParents(final List<String> target, final List<List<String>> read) {
        final var parents = range(1, target.size())
                .mapToObj(size -> target.subList(0, size))
                .filter(parent -> read.stream().noneMatch(found -> paths.startsWith(found, parent)));
        return concat(Stream.of(target), parents);
    }
}
