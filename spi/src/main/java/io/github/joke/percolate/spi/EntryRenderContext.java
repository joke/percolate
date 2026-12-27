package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/** What an {@link EntryCodegen} weaves the result from. */
public interface EntryRenderContext {

    /** The value that has the entries, as an expression. */
    CodeBlock source();

    /** The name of the variable of one entry. It is the one that the engine gave to read the key and the value. */
    String entry();

    /** A name that is new in the method, for a variable of the result. */
    String result();

    /** The converted key. */
    ScopeBody key();

    /** The converted value. */
    ScopeBody value();
}
