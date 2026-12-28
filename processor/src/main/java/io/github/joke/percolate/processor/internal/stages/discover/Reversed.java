package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Subject;
import java.util.Set;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

// The two methods of one derivation: the declarations of both, the names of their source parameters, and the place of
// the reverse declaration.
@Value
class Reversed {
    MethodDirectives first;
    MethodDirectives own;
    String firstSource;
    String ownSource;

    // The names of the ambient parameters of the first method.
    Set<String> ambient;

    Subject subject;

    @VisibleForTesting
    String firstName() {
        return "'" + Signatures.of(first.getMethod()) + "'";
    }
}
