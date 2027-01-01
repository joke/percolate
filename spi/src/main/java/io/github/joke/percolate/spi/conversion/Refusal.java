package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.spi.Subject;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.EqualsAndHashCode;
import lombok.Value;

import static io.github.joke.percolate.spi.Subjects.none;

/** Why a strategy does not reach a goal that is recognisably its own. It is reported only if the goal has no plan. */
@Value
@EqualsAndHashCode(callSuper = false)
public class Refusal extends ConversionAnswer {

    Subject subject;

    /** The reason for the place of the goal, or empty if it does not apply there. It does not end with a period. */
    Function<Place, Optional<String>> reason;

    /** Whether this reason counts only if no other reason explains the missing plan. */
    boolean fallback;

    /** What the author can do, for the place of the goal, or empty if the reason has no such advice. */
    Function<Place, Optional<String>> correction;

    public static Refusal of(final Subject subject, final String reason) {
        return new Refusal(subject, place -> Optional.of(reason), false, place -> Optional.empty());
    }

    public static Refusal at(final Function<Place, Optional<String>> reason) {
        return new Refusal(none(), reason, false, place -> Optional.empty());
    }

    public Refusal asFallback(final boolean isFallback) {
        return new Refusal(subject, reason, isFallback, correction);
    }

    /** This refusal with the advice that solves it. */
    public Refusal correcting(final String advice) {
        return correcting(place -> advice);
    }

    /** This refusal with advice that depends on the place of the goal. */
    public Refusal correcting(final Function<Place, String> advice) {
        return new Refusal(subject, reason, fallback, place -> Optional.of(advice.apply(place)));
    }

    @Override
    public void match(
            final Consumer<Rule> onRule, final Consumer<Refusal> onRefusal, final Consumer<Decline> onDecline) {
        onRefusal.accept(this);
    }
}
