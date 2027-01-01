package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import java.util.Set;
import javax.lang.model.element.TypeElement;
import lombok.Value;

@Value
final class MethodImpl {
    ResolvedMethod method;
    CodeBlock body;
    Set<TypeElement> requiredMapperDeps;

    // Whether the body has a cast to an array of a generic type, which javac reports as unchecked.
    boolean unchecked;
}
