package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import lombok.Value;

/**
 * One body that a strategy places in its code: a branch of a {@link BranchCodegen}, or the key or the value of an
 * {@link EntryCodegen}. It has the local variables that its value needs, and the value.
 */
@Value
public class ScopeBody {

    /** The statements that declare the local variables of this body. It is empty if the value needs none. */
    CodeBlock declarations;

    /** The result of the body as one expression. */
    CodeBlock value;
}
