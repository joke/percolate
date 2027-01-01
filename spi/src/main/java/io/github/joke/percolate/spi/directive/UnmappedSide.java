package io.github.joke.percolate.spi.directive;

/** A side of a mapping that has a level for unmapped properties. */
public enum UnmappedSide {

    /** A property of the target that nothing sets. */
    TARGET,

    /** A property of a source that nothing reads. */
    SOURCE
}
