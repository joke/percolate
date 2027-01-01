package io.github.joke.percolate.spi.directive;

import io.github.joke.percolate.spi.Subject;

/**
 * What a {@link DirectiveReader} can declare about a mapper type: how unmapped properties are reported. A
 * {@link DirectiveSink} declares the same for one method, and the level of the method wins.
 */
public interface LevelSink {

    /** Declares the level of {@code side}. A side that is not declared keeps the level of the next outer place. */
    void unmapped(UnmappedSide side, UnmappedLevel level);

    /**
     * Rejects what the author wrote, with {@code message} reported verbatim at {@code subject} as a permanent error.
     * The core neither interprets nor rewords it, so the reader — not the core — owns the vocabulary of its own
     * annotation's rules.
     */
    void reject(Subject subject, String message);
}
