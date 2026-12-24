package io.github.joke.percolate.spi;

import java.util.Set;

/**
 * Declares types whose content is never {@code null}, such as {@code Optional}. A type argument of such a type is
 * {@link Nullability#NON_NULL}, unless an annotation says something different: neither a null mark nor the compiler
 * option {@code percolate.nullness.default} applies to it. Loaded via {@code ServiceLoader} like
 * {@link ExpansionStrategy}; a {@link Container} usually implements it for its own kind.
 */
@FunctionalInterface
public interface NonNullContent {

    /** The qualified names of the types whose content is never {@code null}. */
    Set<String> typeNames();
}
