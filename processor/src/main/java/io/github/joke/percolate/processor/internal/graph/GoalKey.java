package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Value;
import lombok.experimental.Accessors;

import static java.lang.String.join;
import static lombok.EqualsAndHashCode.CacheStrategy.LAZY;

// The goal "the source becomes the target" with all that its answer can depend on (design D2 of change
// conversion-goals). Two equal keys are one goal of the search, wherever they are asked. A key without options and
// members knows nothing about its binding.
@Value
@Builder(toBuilder = true)
@EqualsAndHashCode(cacheStrategy = LAZY)
public class GoalKey implements Goal {

    @Getter
    @Accessors(fluent = true)
    Optional<TypeUse> source;

    // The rest of the declared source path, which is read before the conversion.
    List<String> path;

    @Getter
    @Accessors(fluent = true)
    TypeUse target;

    Binding binding;

    // All inputs for a target with members, else only the ambient ones. The root has all of them.
    MethodInputs inputs;

    // An element must not disappear.
    boolean element;

    // Whether the goal is below a default. A conversion costs slightly more here, so a default is used as early as
    // possible.
    boolean argument;

    // The generated method, as long as the source is not a part of the source of that method. A call of an equal method
    // never ends then.
    Optional<ResolvedMethod> caller;

    // The depth of the deepest type that a declaration on the way to this goal names (design D4). It limits the types
    // of the premises. It is no part of the key: it only decides if a premise is an error.
    @EqualsAndHashCode.Exclude
    int ceiling;

    @Override
    public Set<String> members() {
        return binding.declaredMembers();
    }

    @Override
    public List<DirectiveInput> options() {
        return binding.getOptions();
    }

    @Override
    public boolean isElement() {
        return element;
    }

    public boolean isStructural() {
        return binding.isStructural();
    }

    // The question as a person writes it.
    public String text() {
        final var from = source.map(TypeUse::text).orElse("()");
        final var steps = path.isEmpty() ? "" : "." + join(".", path);
        return from + steps + " → " + target.text() + (element ? " (element)" : "");
    }
}
