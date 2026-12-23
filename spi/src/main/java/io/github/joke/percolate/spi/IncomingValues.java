package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import javax.lang.model.type.TypeMirror;

public interface IncomingValues {
    CodeBlock single();

    CodeBlock byGroupPosition(int idx);

    CodeBlock byName(String slotName);

    /**
     * The reference to a class-level member this operation requested via a {@link MemberRequest}, by its
     * {@code dedupKey} — the allocated name of the emitted field or method, whichever shape was requested.
     */
    CodeBlock member(String dedupKey);

    /**
     * A new name for the parameter of a lambda that takes a value of {@code type}. No other name in the generated method
     * is equal to it. Each call gives a different name.
     */
    String lambdaName(TypeMirror type);
}
