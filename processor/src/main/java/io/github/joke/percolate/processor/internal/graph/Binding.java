package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;
import static lombok.EqualsAndHashCode.CacheStrategy.LAZY;

// What the author declared for one target: its source path or its options, and the same for each of its members. It is
// a part of the key of a goal (design D2 of change conversion-goals). Two bindings with options of two annotations are
// never equal, because each input keeps its own position.
@Value
@AllArgsConstructor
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
    Set<String> ignored;

    // The type of each member property that accepts more than one, as the type of its source selects it.
    Map<String, TypeUse> selected;

    // The name of the method that gives the target.
    @With
    Optional<String> using;

    // The mappings that the author declared for subtypes of the source. Only the return value has them.
    @With
    List<DirectiveInput> branches;

    // The mappings of equal names for the properties of this target. The resolution of names replaces them by the
    // members that they supply, so a tree that the search uses has none.
    @With
    List<Fill> fills;

    public Binding(
            final List<DirectiveInput> options,
            final Map<String, Binding> members,
            final List<String> sourcePath,
            final boolean bound,
            final Set<String> ignored) {
        this(options, members, sourcePath, bound, ignored, Map.of());
    }

    public Binding(
            final List<DirectiveInput> options,
            final Map<String, Binding> members,
            final List<String> sourcePath,
            final boolean bound,
            final Set<String> ignored,
            final Map<String, TypeUse> selected) {
        this(options, members, sourcePath, bound, ignored, selected, Optional.empty());
    }

    public Binding(
            final List<DirectiveInput> options,
            final Map<String, Binding> members,
            final List<String> sourcePath,
            final boolean bound,
            final Set<String> ignored,
            final Map<String, TypeUse> selected,
            final Optional<String> using) {
        this(options, members, sourcePath, bound, ignored, selected, using, List.of(), List.of());
    }

    // Whether the target is made from more goals than one, so that there is no one source.
    public boolean isStructural() {
        return !members.isEmpty() || !ignored.isEmpty();
    }

    // Whether the author declared parts of the target, so that the target is built as its class says.
    public boolean isBuilt() {
        return !declaredMembers().isEmpty() || !ignored.isEmpty() || !fills.isEmpty();
    }

    // Whether the named method gets the parameters by their names: the author declared no source, and none for a
    // default.
    public boolean isByName() {
        return bound && using.isPresent() && sourcePath.isEmpty() && !members.containsKey(ARGUMENT);
    }

    public Optional<Binding> member(final String name) {
        return Optional.ofNullable(members.get(name));
    }

    // The properties that are supplied. The argument of a default is none of them.
    public Set<String> declaredMembers() {
        return members.keySet().stream()
                .filter(name -> !ARGUMENT.equals(name))
                .collect(toCollection(LinkedHashSet::new));
    }

    // The source of a target that is made from one goal.
    public List<String> directPath() {
        return isStructural() ? List.of() : sourcePath;
    }

    // The options of each target, by the path of the target. The branches stand with those of their target.
    public Map<String, List<DirectiveInput>> optionsByTarget() {
        final var found = new LinkedHashMap<String, List<DirectiveInput>>();
        collectOptions("", found);
        return found;
    }

    @VisibleForTesting
    void collectOptions(final String path, final Map<String, List<DirectiveInput>> found) {
        final var declared = concat(options.stream(), branches.stream()).collect(toUnmodifiableList());
        if (!declared.isEmpty()) {
            found.put(path, declared);
        }
        members.entrySet().stream()
                .filter(member -> !ARGUMENT.equals(member.getKey()))
                .forEach(member -> member.getValue()
                        .collectOptions(path.isEmpty() ? member.getKey() : path + "." + member.getKey(), found));
    }
}
