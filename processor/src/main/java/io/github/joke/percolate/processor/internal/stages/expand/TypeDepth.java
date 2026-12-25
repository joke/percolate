package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// How deeply a type is nested: 1 for a type without parts, and one more than its deepest part else.
@NoArgsConstructor(onConstructor_ = @Inject)
public class TypeDepth {

    @VisibleForTesting
    int of(final TypeUse type) {
        return 1 + type.getArguments().stream().mapToInt(this::of).max().orElse(0);
    }
}
