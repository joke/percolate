package io.github.joke.percolate.spi;

import java.util.Optional;
import java.util.function.Consumer;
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

    public static Refusal of(final Subject subject, final String message) {
        return new Refusal(subject, place -> Optional.of(message), false);
    }

    public static Refusal at(final Function<Place, Optional<String>> text) {
        return new Refusal(none(), text, false);
    }

    public Refusal asFallback(final boolean isFallback) {
        return new Refusal(subject, text, isFallback);
    }

    @Override
    public void match(final Consumer<Rule> onRule, final Consumer<Refusal> onRefusal) {
        onRefusal.accept(this);
    }
}
