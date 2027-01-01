package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;

import static java.util.stream.Collectors.toUnmodifiableList;

/**
 * The question that a strategy answers: how does the source become the target? It names the complete type use of both,
 * so an answer needs no other fact. A goal has no place: equal goals have equal answers.
 */
public interface Goal {

    /** The name of the member that feeds a target whose binding declares a default. */
    String ARGUMENT = "<argument>";

    TypeUse target();

    /** The value that is converted, or empty if the target is a constant, or is made from other goals only. */
    Optional<TypeUse> source();

    /**
     * The name of the method that the author declared for this target, or empty. Only a call of a method with this name
     * gives the target. Such a goal has no options: they apply to the argument of the method, which is a goal of its own.
     */
    default Optional<String> using() {
        return Optional.empty();
    }

    /**
     * Whether the method that {@link #using()} names gets the parameters of the mapper method by their names, because
     * the author declared no source. A rule for such a call has a {@link Premise#input} for each of them.
     */
    default boolean hasNamedArguments() {
        return false;
    }

    /** The options that the author declared for this target. An element has none. */
    List<DirectiveInput> options();

    /**
     * The branches that the author declared for this target, in the order of their declaration. They are no options:
     * a goal with a named method has them, too.
     */
    default List<DirectiveInput> branches() {
        return List.of();
    }

    default Optional<DirectiveInput> option(final String key) {
        return options(key).stream().findFirst();
    }

    default List<DirectiveInput> options(final String key) {
        return options().stream().filter(option -> option.getKey().equals(key)).collect(toUnmodifiableList());
    }
}
