package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.DirectiveInput;
import jakarta.inject.Inject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.NoArgsConstructor;

// Builds the tree of the declared bindings of a method: a node for each target path that a binding names, and for each
// of its parents. The first binding of a path wins; a second one is a different error.
@NoArgsConstructor(onConstructor_ = @Inject)
public class BindingTree {

    Binding of(final MethodDirectives directives) {
        return node(List.of(), directives.getBinds(), directives.getInputsByTarget());
    }

    // The binding of the target at path, from the bindings at and below it.
    Binding node(final List<String> path, final List<Bind> below, final Map<String, List<DirectiveInput>> inputs) {
        final var own = below.stream()
                .filter(bind -> bind.getTargetPath().size() == path.size())
                .findFirst();
        return new Binding(
                inputs.getOrDefault(String.join(".", path), List.of()),
                members(path, below, inputs),
                own.map(Bind::getSourcePath).orElseGet(List::of),
                own.isPresent());
    }

    // In the order of the declarations.
    Map<String, Binding> members(
            final List<String> path, final List<Bind> below, final Map<String, List<DirectiveInput>> inputs) {
        final var byName = below.stream()
                .filter(bind -> bind.getTargetPath().size() > path.size())
                .collect(Collectors.groupingBy(
                        bind -> bind.getTargetPath().get(path.size()), LinkedHashMap::new, Collectors.toList()));
        return Collections.unmodifiableMap(byName.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        member -> node(longer(path, member.getKey()), member.getValue(), inputs),
                        this::first,
                        LinkedHashMap::new)));
    }

    Binding first(final Binding first, final Binding second) {
        return first;
    }

    List<String> longer(final List<String> path, final String name) {
        return java.util.stream.Stream.concat(path.stream(), java.util.stream.Stream.of(name))
                .collect(Collectors.toUnmodifiableList());
    }
}
