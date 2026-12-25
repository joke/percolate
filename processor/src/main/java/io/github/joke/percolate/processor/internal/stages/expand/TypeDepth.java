package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import lombok.NoArgsConstructor;

// How deeply a type is nested: 1 for a type without parts, and one more than its deepest part else.
@NoArgsConstructor(onConstructor_ = @Inject)
public class TypeDepth {

    int of(final TypeUse type) {
        return 1 + type.getArguments().stream().mapToInt(this::of).max().orElse(0);
    }
}
