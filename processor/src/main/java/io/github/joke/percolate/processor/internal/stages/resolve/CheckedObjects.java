package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.spi.ResolveCtx;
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
// at the source of a mapping with an over is a patch. A property of the object at the over is replaced if the target
// has a supply for the same name, which is a member of the binding at the target of the mapping. Each path is resolved
// here, one time, also the path of each property that is data.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class CheckedObjects {

    private final MappingSources mappings;
    private final SourcePaths paths;
    private final TargetNames targets;
    private final SourceData data;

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
                .forEach(object -> objects.merge(object.getPath().names(), object, this::merged));
        objects.replaceAll((names, object) -> withProperties(object, scope.getCtx()));
        return objects;
    }

    @VisibleForTesting
    Stream<SourceCheck.Checked> parameters(final TargetCheck.Scope scope) {
        return scope.getInputs().getAll().stream()
                .filter(input -> !input.isAmbient())
                .map(input -> parameter(scope, input.sourceName()));
    }

    @VisibleForTesting
    SourceCheck.Checked parameter(final TargetCheck.Scope scope, final String name) {
        return new SourceCheck.Checked(
                paths.start(List.of(name), scope.getInputs()), scope.getMethod(), PLAIN, Map.of(), List.of());
    }

    @VisibleForTesting
    SourceCheck.Checked source(final TargetCheck.Scope scope, final Fill fill) {
        return new SourceCheck.Checked(
                paths.resolve(mappings.pathOf(scope, fill), scope.getInputs(), scope.getCtx()),
                fill.getSubject(),
                fill.getOverPath().isEmpty() ? PLAIN : PATCH,
                Map.of(),
                List.of());
    }

    @VisibleForTesting
    SourceCheck.Checked over(final TargetCheck.Scope scope, final Fill fill, final Binding binding) {
        final var over = paths.resolve(fill.getOverPath(), scope.getInputs(), scope.getCtx());
        final var replaced = at(binding, fill.getTargetPath())
                .map(target -> replaced(scope.getCtx(), over, fill.getTargetPath(), target))
                .orElseGet(Map::of);
        return new SourceCheck.Checked(over, fill.getSubject(), BELOW, replaced, List.of());
    }

    // The path of each property of the object that is data.
    @VisibleForTesting
    SourceCheck.Checked withProperties(final SourceCheck.Checked object, final ResolveCtx ctx) {
        return object.withProperties(data.names(object.getPath().getTypes(), ctx).stream()
                .map(name -> paths.below(object.getPath(), name, ctx))
                .collect(toUnmodifiableList()));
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
        return targets.match(name, binding.getMembers().entrySet(), Map.Entry::getKey)
                .map(Map.Entry::getValue);
    }

    // The property of the object at the over for each member of the target, with the name of that member.
    @VisibleForTesting
    Map<SourcePath, String> replaced(
            final ResolveCtx ctx, final SourcePath over, final List<String> target, final Binding node) {
        return node.getMembers().keySet().stream()
                .collect(toMap(name -> paths.below(over, name, ctx), name -> join(".", below(target, name))));
    }

    @VisibleForTesting
    List<String> below(final List<String> path, final String name) {
        return concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    SourceCheck.Checked merged(final SourceCheck.Checked first, final SourceCheck.Checked second) {
        final var replaced = new LinkedHashMap<>(first.getReplaced());
        replaced.putAll(second.getReplaced());
        return new SourceCheck.Checked(
                second.getPath(), place(first, second), standing(first, second), replaced, List.of());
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
