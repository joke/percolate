package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// What an error says about a target path that goes into a sequence, or about a sequence that a mapping of equal names
// would fill.
@NoArgsConstructor(onConstructor_ = @Inject)
public class SequenceTexts {

    // A target that only a mapping of equal names declares has no part to name.
    @VisibleForTesting
    String of(final String target, final TypeUse type, final String part) {
        return part.isEmpty() ? filled(target, type) : into(type, part);
    }

    @VisibleForTesting
    String into(final TypeUse type, final String part) {
        return "the target '" + part + "' is a property of one element of " + type.text()
                + ", and a path cannot go into a sequence. Declare this @Map on a method that creates one element";
    }

    @VisibleForTesting
    String filled(final String target, final TypeUse type) {
        return target + " is a " + type.text() + ", and @MapAll fills the properties of one object. Declare"
                + " @MapAll on a method that creates one element";
    }
}
