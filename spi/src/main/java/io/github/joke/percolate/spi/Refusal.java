package io.github.joke.percolate.spi;

import java.util.Optional;
import java.util.function.Function;
import lombok.EqualsAndHashCode;
import lombok.Value;

import static io.github.joke.percolate.spi.Subjects.none;

/** Why a strategy does not reach a goal that is recognisably its own. It is reported only if the goal has no plan. */
@Value
@EqualsAndHashCode(callSuper = false)
public class Refusal extends Answer {

    Subject subject;

    /** The text for the place of the goal, or empty if the reason does not apply there. */
    Function<Place, Optional<String>> text;

    /** Whether this reason counts only if no other reason explains the missing plan. */
    boolean fallback;

    /** The call that this reason is about. A call that would never end has another reason. */
    Optional<MethodCandidate> call;

    public static Refusal of(final Subject subject, final String message) {
        return new Refusal(subject, place -> Optional.of(message), false, Optional.empty());
    }

    public static Refusal at(final Function<Place, Optional<String>> text) {
        return new Refusal(none(), text, false, Optional.empty());
    }

    public Refusal asFallback(final boolean isFallback) {
        return new Refusal(subject, text, isFallback, call);
    }

    public Refusal calling(final MethodCandidate candidate) {
        return new Refusal(subject, text, fallback, Optional.of(candidate));
    }
}
