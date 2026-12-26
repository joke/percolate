package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import lombok.Value;

/** One body of a {@link BranchCodegen}: the local variables that its value needs, and the value. */
@Value
public class BranchBody {

    /** The statements that declare the local variables of this body. It is empty if the value needs none. */
    CodeBlock declarations;

    /** The result of the body as one expression. */
    CodeBlock value;
}
