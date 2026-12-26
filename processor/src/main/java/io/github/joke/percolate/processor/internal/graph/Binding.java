package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.Goal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toCollection;
import static lombok.EqualsAndHashCode.CacheStrategy.LAZY;

// What the author declared for one target: its source path or its options, and the same for each of its members. It is
// a part of the key of a goal (design D2 of change conversion-goals). Two bindings with options of two annotations are
// never equal, because each input keeps its own position.
@Value
@EqualsAndHashCode(cacheStrategy = LAZY)
public class Binding {

    // The binding of each target that needs none, for example of an element.
    public static final Binding NONE = new Binding(List.of(), Map.of(), List.of(), false, Set.of());

    List<DirectiveInput> options;

    // In the order of the declarations. The pseudo member of a default is one of them.
    Map<String, Binding> members;

    List<String> sourcePath;

    // Whether the author declared what this target itself is made from. A table of options alone does not.
    boolean bound;

    // The properties that the author leaves to the default of the class.
    Set<String> unset;

    // Whether the target is made from more goals than one, so that there is no one source.
    public boolean isStructural() {
        return !members.isEmpty() || !unset.isEmpty();
    }

    // Whether the author declared parts of the target, so that the target is built as its class says.
    public boolean isBuilt() {
        return !declaredMembers().isEmpty() || !unset.isEmpty();
    }

    public Optional<Binding> member(final String name) {
        return Optional.ofNullable(members.get(name));
    }

    // The properties that are supplied. The argument of a default is none of them.
    public Set<String> declaredMembers() {
        return members.keySet().stream()
                .filter(name -> !Goal.ARGUMENT.equals(name))
                .collect(toCollection(LinkedHashSet::new));
    }

    // The source of a target that is made from one goal.
    public List<String> directPath() {
        return isStructural() ? List.of() : sourcePath;
    }

    // The options of each target, by the path of the target.
    public Map<String, List<DirectiveInput>> optionsByTarget() {
        final var found = new LinkedHashMap<String, List<DirectiveInput>>();
        collectOptions("", found);
        return found;
    }

    @VisibleForTesting
    void collectOptions(final String path, final Map<String, List<DirectiveInput>> found) {
        if (!options.isEmpty()) {
            found.put(path, options);
        }
        members.entrySet().stream()
                .filter(member -> !Goal.ARGUMENT.equals(member.getKey()))
                .forEach(member -> member.getValue()
                        .collectOptions(path.isEmpty() ? member.getKey() : path + "." + member.getKey(), found));
    }
}
