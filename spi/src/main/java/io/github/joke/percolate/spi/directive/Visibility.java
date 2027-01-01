package io.github.joke.percolate.spi.directive;

/**
 * Whether a scope input that a {@link DirectiveReader} publishes with {@link CallableSink#scopeInput} is reachable only
 * within its own scope, or also by name from a descendant scope.
 */
public enum Visibility {

    /** Reachable only within the declaring scope. */
    LOCAL,

    /** Additionally reachable by name from a descendant scope, walking to the nearest ancestor declaring it. */
    INHERITED
}
