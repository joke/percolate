package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.spi.Subject;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.BELOW;
import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.PATCH;
import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.PLAIN;
import static java.lang.String.join;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// The objects whose data the check of the source reads, by their path: each parameter without @Ambient, and each object
// at the source path or the over path of a mapping of equal names (design D4 of change add-patch-mapping). The object
// at
// the source of a mapping with an over is a patch. A property of the object at the over is replaced if the target has a
// supply for the same name, which is a member of the binding at the target of the mapping.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class CheckedObjects {

    private final MappingSources mappings;
    private final SourcePathCheck sourcePaths;
    private final PathMatch match;

    // The facts of one path are put together. The message of an object of a mapping stands at the mapping.
    @VisibleForTesting
    Map<List<String>, SourceCheck.Checked> of(
            final TargetCheck.Scope scope, final List<Fill> fills, final Binding binding) {
        final var objects = new LinkedHashMap<List<String>, SourceCheck.Checked>();
        concat(
                        parameters(scope),
                        concat(
                                fills.stream().map(fill -> source(scope, fill)),
                                fills.stream()
                                        .filter(fill -> !fill.getOverPath().isEmpty())
                                        .map(fill -> over(scope, fill, binding))))
                .forEach(object -> objects.merge(object.getPath(), object, this::merged));
        return objects;
    }

    @VisibleForTesting
    Stream<SourceCheck.Checked> parameters(final TargetCheck.Scope scope) {
        return scope.getInputs().getAll().stream()
                .filter(input -> !input.isAmbient())
                .map(input -> parameter(input, scope.getMethod()));
    }

    @VisibleForTesting
    SourceCheck.Checked parameter(final Input input, final Subject method) {
        return new SourceCheck.Checked(List.of(input.sourceName()), List.of(input.getType()), method, PLAIN, Map.of());
    }

    @VisibleForTesting
    SourceCheck.Checked source(final TargetCheck.Scope scope, final Fill fill) {
        return object(
                scope,
                mappings.pathOf(scope, fill),
                fill.getSubject(),
                fill.getOverPath().isEmpty() ? PLAIN : PATCH,
                Map.of());
    }

    @VisibleForTesting
    SourceCheck.Checked over(final TargetCheck.Scope scope, final Fill fill, final Binding binding) {
        final var replaced = at(binding, fill.getTargetPath())
                .map(target -> replaced(fill, target))
                .orElseGet(Map::of);
        return object(scope, fill.getOverPath(), fill.getSubject(), BELOW, replaced);
    }

    // The binding at a target path as the author writes it: a member has the name of its property.
    @VisibleForTesting
    Optional<Binding> at(final Binding binding, final List<String> path) {
        return path.isEmpty()
                ? Optional.of(binding)
                : member(binding, path.get(0)).flatMap(found -> at(found, path.subList(1, path.size())));
    }

    @VisibleForTesting
    Optional<Binding> member(final Binding binding, final String name) {
        return Optional.ofNullable(binding.getMembers().get(name)).or(() -> binding.getMembers().entrySet().stream()
                .filter(entry -> match.isSameName(entry.getKey(), name))
                .map(Map.Entry::getValue)
                .findFirst());
    }

    // The property of the object at the over for each member of the target, with the name of that member.
    @VisibleForTesting
    Map<List<String>, String> replaced(final Fill fill, final Binding node) {
        return node.getMembers().keySet().stream()
                .collect(toMap(
                        name -> below(fill.getOverPath(), name), name -> join(".", below(fill.getTargetPath(), name))));
    }

    @VisibleForTesting
    List<String> below(final List<String> path, final String name) {
        return concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    SourceCheck.Checked object(
            final TargetCheck.Scope scope,
            final List<String> path,
            final Subject subject,
            final SourceCheck.Standing standing,
            final Map<List<String>, String> replaced) {
        final var types = sourcePaths.types(path, scope.getInputs(), scope.getCtx());
        return new SourceCheck.Checked(path, types, subject, standing, replaced);
    }

    @VisibleForTesting
    SourceCheck.Checked merged(final SourceCheck.Checked first, final SourceCheck.Checked second) {
        final var replaced = new LinkedHashMap<>(first.getReplaced());
        replaced.putAll(second.getReplaced());
        return new SourceCheck.Checked(
                second.getPath(), second.getTypes(), place(first, second), standing(first, second), replaced);
    }

    // The later object has the place, unless only the earlier one belongs to a mapping with an over.
    @VisibleForTesting
    Subject place(final SourceCheck.Checked first, final SourceCheck.Checked second) {
        return first.getStanding() != PLAIN && second.getStanding() == PLAIN ? first.getSubject() : second.getSubject();
    }

    @VisibleForTesting
    SourceCheck.Standing standing(final SourceCheck.Checked first, final SourceCheck.Checked second) {
        return first.getStanding().compareTo(second.getStanding()) > 0 ? first.getStanding() : second.getStanding();
    }
}
