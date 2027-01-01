package io.github.joke.percolate.spi.directive;

/** How an unmapped property is reported. The level never changes the generated code. */
public enum UnmappedLevel {

    /** The compilation fails. */
    ERROR,

    /** The mapper is generated, and the compiler gives a warning. */
    WARN,

    /** Nothing is reported. */
    IGNORE
}
