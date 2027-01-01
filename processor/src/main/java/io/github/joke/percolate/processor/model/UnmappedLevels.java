package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.directive.UnmappedLevel;
import io.github.joke.percolate.spi.directive.UnmappedSide;
import java.util.Map;
import lombok.Value;

import static io.github.joke.percolate.spi.directive.UnmappedLevel.ERROR;
import static io.github.joke.percolate.spi.directive.UnmappedLevel.IGNORE;
import static io.github.joke.percolate.spi.directive.UnmappedSide.SOURCE;
import static io.github.joke.percolate.spi.directive.UnmappedSide.TARGET;

// The level of each side for unmapped properties, as it applies at one place: the compiler options, the mapper type, or
// a method. No later stage knows where a level comes from.
@Value
public class UnmappedLevels {

    // The levels without any declaration: a property of the target that nothing sets is an error, and a property of a
    // source that nothing reads is not reported.
    public static final UnmappedLevels DEFAULTS = new UnmappedLevels(ERROR, IGNORE);

    UnmappedLevel target;
    UnmappedLevel source;

    // These levels, with the declared one for each side that a more exact place states.
    public UnmappedLevels with(final Map<UnmappedSide, UnmappedLevel> declared) {
        return new UnmappedLevels(declared.getOrDefault(TARGET, target), declared.getOrDefault(SOURCE, source));
    }
}
