package io.github.joke.percolate.processor;

import io.github.joke.percolate.spi.type.Nullability;
import java.util.Set;
import lombok.Value;

// The options that decide how nullness is read (the percolate.nullness.* options).
@Value
public class NullnessOptions {

    Set<String> customNullableAnnotations;
    Set<String> customNonNullAnnotations;

    // The nullness of a position that has no annotation and no mark.
    Nullability nullnessDefault;

    // Whether the error for hidden annotations of compiled classes is switched off.
    boolean ignoreUnreadable;

    public NullnessOptions(
            final Set<String> customNullableAnnotations,
            final Set<String> customNonNullAnnotations,
            final Nullability nullnessDefault,
            final boolean ignoreUnreadable) {
        this.customNullableAnnotations = Set.copyOf(customNullableAnnotations);
        this.customNonNullAnnotations = Set.copyOf(customNonNullAnnotations);
        this.nullnessDefault = nullnessDefault;
        this.ignoreUnreadable = ignoreUnreadable;
    }
}
