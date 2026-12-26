package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import javax.lang.model.type.TypeMirror;
import lombok.Value;

/** One branch of a {@link BranchCodegen}: the subtype, the variable that holds the value as it, and its body. */
@Value
public class Branch {

    /** The subtype of the source that the branch applies to. */
    TypeMirror type;

    /** The name of the variable of the type {@link #getType()} that the body reads. No other name is equal to it. */
    String variable;

    /**
     * The statement that declares {@link #getVariable()} with a cast of the source, for code without pattern variables.
     * It follows the options for local variables.
     */
    CodeBlock cast;

    BranchBody body;
}
