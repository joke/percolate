package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.NamedMethod;
import io.github.joke.percolate.spi.DirectiveInput;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.Collections.unmodifiableMap;
import static java.util.Collections.unmodifiableSet;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Builds the tree of the declared bindings of a method: a node for each target path that a declaration names, and for
// each of its parents. The first binding of a path wins; a second one is a different error.
@NoArgsConstructor(onConstructor_ = @Inject)
public class BindingTree {

    @VisibleForTesting
    public Binding of(final MethodDirectives directives) {
        final var tree = node(
                List.of(),
                directives.getBinds(),
                directives.getIgnoredTargets(),
                directives.getFills(),
                directives.getInputsByTarget());
        return named(tree, "", directives.getMethods()).withBranches(directives.getBranches());
    }

    // The tree with the named method of each target. The argument of a default is never named.
    @VisibleForTesting
    Binding named(final Binding binding, final String path, final Map<String, NamedMethod> methods) {
        final var members = new LinkedHashMap<String, Binding>();
        binding.getMembers()
                .forEach((name, member) ->
                        members.put(name, named(member, path.isEmpty() ? name : path + "." + name, methods)));
        return new Binding(
                        binding.getOptions(),
                        unmodifiableMap(members),
                        binding.getSourcePath(),
                        binding.isBound(),
                        binding.getIgnored(),
                        binding.getSelected(),
                        Optional.ofNullable(methods.get(path)).map(NamedMethod::getName))
                .withFills(binding.getFills());
    }

    // The binding of the target at path, from the declarations at and below it.
    @VisibleForTesting
    Binding node(
            final List<String> path,
            final List<Bind> below,
            final List<IgnoredPath> ignoredTargets,
            final List<Fill> fills,
            final Map<String, List<DirectiveInput>> inputs) {
        final var own = below.stream()
                .filter(bind -> bind.getTargetPath().size() == path.size())
                .findFirst();
        return new Binding(
                        inputs.getOrDefault(join(".", path), List.of()),
                        members(path, below, ignoredTargets, fills, inputs),
                        own.map(Bind::getSourcePath).orElseGet(List::of),
                        own.isPresent(),
                        ignoredAt(path, ignoredTargets))
                .withFills(fillsAt(path, fills));
    }

    @VisibleForTesting
    List<Fill> fillsAt(final List<String> path, final List<Fill> fills) {
        return fills.stream()
                .filter(fill -> fill.getTargetPath().size() == path.size())
                .collect(toUnmodifiableList());
    }

    // The names that are ignored directly below path.
    @VisibleForTesting
    Set<String> ignoredAt(final List<String> path, final List<IgnoredPath> ignoredTargets) {
        final var names = new LinkedHashSet<String>();
        ignoredTargets.stream()
                .map(IgnoredPath::getTargetPath)
                .filter(found -> found.size() == path.size() + 1)
                .forEach(found -> names.add(found.get(path.size())));
        return unmodifiableSet(names);
    }

    // In the order of the declarations. A name exists if a declaration goes below it, or if a mapping of equal names
    // has it as its target.
    @VisibleForTesting
    Map<String, Binding> members(
            final List<String> path,
            final List<Bind> below,
            final List<IgnoredPath> ignoredTargets,
            final List<Fill> fills,
            final Map<String, List<DirectiveInput>> inputs) {
        final var binds = below.stream()
                .filter(bind -> bind.getTargetPath().size() > path.size())
                .collect(groupingBy(bind -> bind.getTargetPath().get(path.size()), LinkedHashMap::new, toList()));
        final var ignored = ignoredTargets.stream()
                .filter(entry -> entry.getTargetPath().size() > path.size() + 1)
                .collect(groupingBy(entry -> entry.getTargetPath().get(path.size()), LinkedHashMap::new, toList()));
        final var filled = fills.stream()
                .filter(fill -> fill.getTargetPath().size() > path.size())
                .collect(groupingBy(fill -> fill.getTargetPath().get(path.size()), LinkedHashMap::new, toList()));
        final var members = new LinkedHashMap<String, Binding>();
        Stream.of(binds.keySet(), ignored.keySet(), filled.keySet())
                .flatMap(Set::stream)
                .forEach(name -> members.computeIfAbsent(
                        name,
                        member -> node(
                                longer(path, member),
                                binds.getOrDefault(member, List.of()),
                                ignored.getOrDefault(member, List.of()),
                                filled.getOrDefault(member, List.of()),
                                inputs)));
        return unmodifiableMap(members);
    }

    @VisibleForTesting
    List<String> longer(final List<String> path, final String name) {
        return concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
    }
}
