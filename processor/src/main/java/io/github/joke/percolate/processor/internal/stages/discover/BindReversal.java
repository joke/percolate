package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.processor.model.MethodDirectives;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.lang.String.join;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// The derived bindings (design D3 of change add-reverse-mapping): the target and the source of each line are
// exchanged. A line without a source in the parameter gives none.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class BindReversal {

    private final TargetPaths paths;
    private final InputReversal inputs;

    @VisibleForTesting
    void reverse(final Reversed reversed, final List<Line> lines, final Derived derived) {
        final var open = lines.stream()
                .filter(line -> line.startsAt(reversed.getFirstSource()))
                .filter(line -> !isOwn(reversed.getOwn(), target(line)))
                .collect(toUnmodifiableList());
        open.stream().filter(line -> isNamed(reversed, line)).forEach(line -> refuseNamed(reversed, line, derived));
        final var exchanged =
                open.stream().filter(line -> !isNamed(reversed, line)).collect(toUnmodifiableList());
        final var colliding = colliding(reversed, exchanged, derived);
        exchanged.stream().filter(line -> !colliding.contains(line)).forEach(line -> add(reversed, line, derived));
        // The options of the return value that no line has, such as an enum entry.
        if (lines.stream().noneMatch(line -> line.getTarget().isEmpty())) {
            inputs.reverse(reversed, List.of(), List.of(), derived);
        }
    }

    // The target of the derived line: the source without the parameter.
    @VisibleForTesting
    List<String> target(final Line line) {
        return line.getSource().subList(1, line.getSource().size());
    }

    // An own declaration replaces each derived line whose target is equal to its target, contains it or is inside it.
    @VisibleForTesting
    boolean isOwn(final MethodDirectives own, final List<String> target) {
        final var bound = own.getBinds().stream().map(Bind::getTargetPath).filter(path -> !path.contains(ARGUMENT));
        final var ignored = own.getIgnoredTargets().stream().map(IgnoredPath::getPath);
        return concat(bound, ignored).anyMatch(path -> paths.overlap(path, target));
    }

    @VisibleForTesting
    boolean isNamed(final Reversed reversed, final Line line) {
        return reversed.getFirst().getMethods().containsKey(join(".", line.getTarget()));
    }

    @VisibleForTesting
    void refuseNamed(final Reversed reversed, final Line line, final Derived derived) {
        derived.getErrors()
                .add("the line for " + paths.described(line.getTarget()) + " from '" + join(".", line.getSource())
                        + "' of " + reversed.firstName() + " has using, and a method cannot be reversed. Add an own"
                        + " @Map for " + paths.described(target(line)) + " to this method");
    }

    // The lines whose derived targets are equal or contain each other, with one error for each outermost target.
    @VisibleForTesting
    List<Line> colliding(final Reversed reversed, final List<Line> lines, final Derived derived) {
        final var shared = lines.stream()
                .map(this::target)
                .filter(target -> lines.stream()
                        .map(this::target)
                        .noneMatch(other -> other.size() < target.size() && paths.startsWith(target, other)))
                .distinct()
                .filter(target ->
                        sharing(lines, target).stream().skip(1).findAny().isPresent())
                .collect(toUnmodifiableList());
        shared.forEach(target -> derived.getErrors().add(collision(reversed, sharing(lines, target), target)));
        return shared.stream()
                .flatMap(target -> sharing(lines, target).stream())
                .collect(toUnmodifiableList());
    }

    // The lines that set the target or a part of it.
    @VisibleForTesting
    List<Line> sharing(final List<Line> lines, final List<String> target) {
        return lines.stream()
                .filter(line -> paths.startsWith(target(line), target))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    String collision(final Reversed reversed, final List<Line> lines, final List<String> target) {
        return "the lines for "
                + lines.stream().map(line -> paths.described(line.getTarget())).collect(joining(" and "))
                + " of " + reversed.firstName() + " both set " + paths.described(target) + " or a part of it in this"
                + " direction. Add an own @Map for " + paths.described(target) + " to this method";
    }

    @VisibleForTesting
    void add(final Reversed reversed, final Line line, final Derived derived) {
        final var target = target(line);
        derived.getBinds()
                .add(new Bind(target, paths.below(reversed.getOwnSource(), line.getTarget()), reversed.getSubject()));
        inputs.reverse(reversed, line.getTarget(), target, derived);
    }
}
