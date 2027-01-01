package io.github.joke.percolate.spi.conversion;

import java.util.Optional;
import java.util.function.Consumer;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * Why a strategy offers no route to a goal. It is no error by itself and it never replaces the reason of a
 * {@link Refusal}: an error names it only if the goal is the one that keeps a method without a plan.
 */
@Value
@EqualsAndHashCode(callSuper = false)
public class Decline extends ConversionAnswer {

    /** The name of the route, such as "a method of the mapper". */
    String route;

    /** Why the strategy offers nothing. It does not end with a period. */
    String reason;

    /** What the author can do so that the route exists, or empty. */
    Optional<String> correction;

    public static Decline of(final String route, final String reason) {
        return new Decline(route, reason, Optional.empty());
    }

    /** This decline with the advice that would give the route. */
    public Decline correcting(final String advice) {
        return new Decline(route, reason, Optional.of(advice));
    }

    @Override
    public void match(
            final Consumer<Rule> onRule, final Consumer<Refusal> onRefusal, final Consumer<Decline> onDecline) {
        onDecline.accept(this);
    }
}
