package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.Modifiability;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Value;
import lombok.experimental.Accessors;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;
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

    // Whether the goal is a step inside of a chain of conversions, which limits what can reach it.
    Chain chain;

    // The generated method, as long as the source is not a part of the source of that method. A call of an equal method
    // never ends then.
    Optional<ResolvedMethod> caller;

    // The named method whose result is the source, or empty. It only says why the goal has no plan.
    @Builder.Default
    Optional<String> returnedBy = Optional.empty();

    // Whether the value feeds a default. An absent value then takes the default.
    boolean defaulted;

    // The depth of the deepest type that a declaration on the way to this goal names (design D4 of change
    // conversion-goals). It limits the types of the premises. It is a part of the key, so that an error does not depend
    // on the goal that is asked first.
    int ceiling;

    // The equality of a type ignores its mark for modifiability, so the marks are a part of the key of their own: two
    // targets that differ only in a mark have different plans.
    @EqualsAndHashCode.Include
    @VisibleForTesting
    List<List<Modifiability>> marks() {
        return concat(
                        concat(source.stream(), Stream.of(target)),
                        inputs.getAll().stream().map(Input::getType))
                .map(TypeUse::modifiabilities)
                .collect(toUnmodifiableList());
    }

    @Override
    public Optional<String> using() {
        return binding.getUsing();
    }

    @Override
    public boolean hasNamedArguments() {
        return binding.isByName();
    }

    // The options of a binding with a named method apply to its argument.
    @Override
    public List<DirectiveInput> options() {
        return using().isPresent() ? List.of() : binding.getOptions();
    }

    @Override
    public List<DirectiveInput> branches() {
        return binding.getBranches();
    }

    public boolean isStructural() {
        return binding.isStructural();
    }

    // The question as a person writes it.
    public String text() {
        final var from = source.map(TypeUse::text).orElse("()");
        final var steps = path.isEmpty() ? "" : "." + join(".", path);
        return from + steps + " → " + target.text();
    }

    public enum Chain {
        // No step of a chain.
        NO_STEP,
        // A value inside of a chain: no generated method is called here.
        STEP,
        // The text that a method of the author reads, made from a value that is no text: nothing converts here.
        TEXT_STEP
    }
}
