package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.stream.Stream;

/**
 * Converts one plain value into another one, such as a number into a text. A conversion gives only
 * {@link ConversionStep steps}, or says why it gives none. It sees only the goal.
 *
 * <p>The weight of a step is the only preference that a conversion can state. The order in which the extensions are
 * asked has no effect on the plan.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}.
 */
public interface Conversion extends Extension {

    /** How the target of {@code goal} is reached, a {@link Refusal} or a {@link Decline} for each way that is not. */
    Stream<? extends ConversionAnswer> conversions(Goal goal, ResolveCtx ctx);
}
