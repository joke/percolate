package io.github.joke.percolate.spi;

import java.util.List;
import java.util.Optional;
import java.util.Set;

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

    /** The members that the author declared for the target. The target is then assembled from them. */
    Set<String> members();

    /** The options that the author declared for this target. An element has none. */
    List<DirectiveInput> options();

    /** Whether the source is an element of a container. An element must not disappear without an error. */
    boolean isElement();

    default Optional<DirectiveInput> option(final String key) {
        return options(key).stream().findFirst();
    }

    default List<DirectiveInput> options(final String key) {
        return options().stream().filter(option -> option.getKey().equals(key)).collect(toUnmodifiableList());
    }
}
