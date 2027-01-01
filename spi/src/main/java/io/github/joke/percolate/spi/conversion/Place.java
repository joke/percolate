package io.github.joke.percolate.spi.conversion;

/**
 * Where a goal was asked, in the words of the author. A goal itself has no place, so only the text of a {@link Refusal}
 * can use it.
 */
public interface Place {

    /** For example: the target 'name' in map(examples.User). */
    String description();

    /** Whether the author declared this target. If not, its type is an intermediate one that a conversion needs. */
    boolean isDeclared();

    boolean isElement();
}
