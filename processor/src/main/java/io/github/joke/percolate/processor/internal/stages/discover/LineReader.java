package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.MethodDirectives;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.util.stream.Collectors.toUnmodifiableList;

// The bindings of a method as lines. A default binds its target without a source, and its argument with it.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class LineReader {

    private final TargetPaths paths;

    // One line for each target; a second one is an error of the first method.
    @VisibleForTesting
    List<Line> lines(final MethodDirectives directives) {
        final var binds = directives.getBinds();
        return binds.stream()
                .filter(bind -> !bind.getTargetPath().contains(ARGUMENT))
                .map(bind -> line(bind, binds))
                .distinct()
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Line line(final Bind bind, final List<Bind> binds) {
        final var target = bind.getTargetPath();
        if (!bind.getSourcePath().isEmpty()) {
            return new Line(target, bind.getSourcePath());
        }
        final var argument = paths.argument(target);
        return new Line(
                target,
                binds.stream()
                        .filter(found -> found.getTargetPath().equals(argument))
                        .map(Bind::getSourcePath)
                        .findFirst()
                        .orElseGet(List::of));
    }
}
