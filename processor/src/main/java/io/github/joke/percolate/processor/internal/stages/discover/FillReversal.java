package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.processor.model.MethodDirectives;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;

// The derived mappings of equal names (design D4 of change add-reverse-mapping). Each fills in the other direction, and
// does not supply a property that the first method filled in a different way, so that no value goes to a property
// that it did not come from.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class FillReversal {

    private final TargetPaths paths;

    @VisibleForTesting
    void reverse(final Reversed reversed, final List<Line> lines, final Derived derived) {
        final var fills = reversed.getFirst().getFills();
        if (fills.stream().anyMatch(fill -> !fill.getOverPath().isEmpty())) {
            derived.getErrors()
                    .add(reversed.firstName() + " takes equal names from two objects, which cannot be reversed");
            return;
        }
        fills.stream()
                .filter(fill -> !fill.getTargetPath().contains(ARGUMENT))
                .flatMap(fill -> derived(reversed, lines, fill).stream())
                .distinct()
                .forEach(derived.getFills()::add);
    }

    // The fill in the other direction, or empty if the source is no part of the parameter, or if an own declaration
    // replaces it.
    @VisibleForTesting
    Optional<Fill> derived(final Reversed reversed, final List<Line> lines, final Fill fill) {
        final var source = source(reversed, fill);
        if (!source.get(0).equals(reversed.getFirstSource())) {
            return Optional.empty();
        }
        final var target = source.subList(1, source.size());
        return isOwn(reversed.getOwn(), target)
                ? Optional.empty()
                : Optional.of(new Fill(
                        target,
                        paths.below(reversed.getOwnSource(), fill.getTargetPath()),
                        List.of(),
                        reversed.getSubject(),
                        true,
                        excluded(reversed.getFirst(), lines, fill.getTargetPath(), source)));
    }

    // A mapping of equal names without a source takes the parameter.
    @VisibleForTesting
    List<String> source(final Reversed reversed, final Fill fill) {
        return fill.getSourcePath().isEmpty() ? List.of(reversed.getFirstSource()) : fill.getSourcePath();
    }

    // An own mapping of equal names at the target replaces it, and so does a declaration that gives the target or an
    // object that contains it. A declaration inside of the target only takes its own property from it.
    @VisibleForTesting
    boolean isOwn(final MethodDirectives own, final List<String> target) {
        final var bound = own.getBinds().stream().map(Bind::getTargetPath);
        final var ignored = own.getIgnoredTargets().stream().map(IgnoredPath::getPath);
        return concat(bound, ignored).anyMatch(container -> paths.startsWith(target, container))
                || own.getFills().stream().anyMatch(fill -> fill.getTargetPath().equals(target));
    }

    // Each property at the target of the fill that the first method names, as a whole or as a part of it, unless it
    // is bound to the property with the same name of the source of the fill.
    @VisibleForTesting
    Set<String> excluded(
            final MethodDirectives first,
            final List<Line> lines,
            final List<String> target,
            final List<String> source) {
        final var bound = lines.stream()
                .filter(line -> !isEqualName(line, target, source))
                .map(Line::getTarget);
        final var ignored = first.getIgnoredTargets().stream().map(IgnoredPath::getPath);
        final var filled = first.getFills().stream().map(Fill::getTargetPath);
        return concat(bound, concat(ignored, filled))
                .filter(path -> path.size() > target.size() && paths.startsWith(path, target))
                .map(path -> path.get(target.size()))
                .collect(toUnmodifiableSet());
    }

    // Whether the line binds one property of the fill to the property of its source that has the same name.
    @VisibleForTesting
    boolean isEqualName(final Line line, final List<String> target, final List<String> source) {
        final var bound = line.getTarget();
        return bound.size() == target.size() + 1
                && paths.startsWith(bound, target)
                && line.getSource()
                        .equals(concat(source.stream(), Stream.of(bound.get(target.size())))
                                .collect(toUnmodifiableList()));
    }
}
