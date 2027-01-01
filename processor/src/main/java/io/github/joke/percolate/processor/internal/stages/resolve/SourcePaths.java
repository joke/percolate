package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.type.Member;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;

// Goes along a source path through the reads of each segment, one time, so that the checks compare what was resolved
// (design D2 of change compare-read-members).
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourcePaths {

    private final SourceReads reads;

    // The first segment is a parameter. A path that does not start with one has no type.
    public SourcePath resolve(final List<String> path, final MethodInputs inputs, final ResolveCtx ctx) {
        return path.size() <= 1
                ? start(path, inputs)
                : below(resolve(path.subList(0, path.size() - 1), inputs, ctx), path.get(path.size() - 1), ctx);
    }

    @VisibleForTesting
    SourcePath start(final List<String> path, final MethodInputs inputs) {
        final var segments = path.stream()
                .map(name -> new SourcePath.Segment(name, Set.of()))
                .collect(toUnmodifiableList());
        final var types = path.stream()
                .flatMap(name -> inputs.published(name).stream())
                .map(Input::getType)
                .collect(toUnmodifiableList());
        return new SourcePath(segments, types);
    }

    // One segment after a path that is resolved. After a wrong segment, only the names remain.
    @VisibleForTesting
    SourcePath below(final SourcePath parent, final String name, final ResolveCtx ctx) {
        final var found = parent.getTypes().stream()
                .flatMap(type -> reads.reads(type, name, ctx))
                .map(SourceReads.Found::getRead)
                .collect(toUnmodifiableList());
        final var members = found.stream()
                .flatMap(read -> read.getMember().stream())
                .map(Member::getElement)
                .collect(toUnmodifiableSet());
        final var segments = concat(parent.getSegments().stream(), Stream.of(new SourcePath.Segment(name, members)))
                .collect(toUnmodifiableList());
        final var types = found.stream().map(Read::getResult).distinct().collect(toUnmodifiableList());
        return new SourcePath(segments, types);
    }
}
