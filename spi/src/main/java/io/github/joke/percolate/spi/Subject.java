package io.github.joke.percolate.spi;

/**
 * An opaque position for the text of an error: where the IDE underlines. A strategy or reader never builds one directly.
 * It gets one from a structured input and only hands it back unchanged, e.g. inside a refusal. Construct one only via
 * {@link Subjects}.
 */
public interface Subject {}
