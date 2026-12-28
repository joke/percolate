package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.ReverseDeclaration;
import java.util.List;
import lombok.Value;

// What the readers declare about one method: its own declarations, and the methods that it says it is the reverse of.
// No stage after discovery sees the second part.
@Value
class ReadMethod {
    MethodDirectives directives;
    List<ReverseDeclaration> reverses;
}
