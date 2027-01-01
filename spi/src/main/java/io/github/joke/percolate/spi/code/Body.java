package io.github.joke.percolate.spi.code;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/**
 * The content of a premise that has a body of its own, such as the element of a sequence or one branch. A code uses it in
 * one of two ways: as a complete {@link #lambda()}, or as {@link #declarations()} and {@link #value()} in a block that
 * the code writes itself.
 */
public interface Body {

    /**
     * The complete lambda, {@code x -> …}, with a block and with a cast where the compiler needs them. A body whose
     * variable the code reads itself, and a body without a variable, have no lambda.
     */
    CodeBlock lambda();

    /**
     * Whether the body gives its variable back unchanged and with the same Java type, so that a code can leave out a call
     * that has no effect.
     */
    boolean isIdentity();

    /** The name of the variable. It exists only if {@link #lambda()} exists. */
    String variable();

    /** The statements that declare the local variables of this body. It is empty if the value needs none. */
    CodeBlock declarations();

    /** The result of the body as one expression. */
    CodeBlock value();
}
