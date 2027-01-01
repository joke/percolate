package io.github.joke.percolate.spi.conversion;

import java.util.function.Consumer;

/**
 * What an extension says about a goal: a {@link Rule} that reaches it, a {@link Refusal} that states why it cannot serve
 * the goal that is its own, or a {@link Decline} that states why it offers no route.
 */
public abstract class Answer {

    Answer() {}

    /** Gives this answer to the consumer of its kind. */
    public abstract void match(Consumer<Rule> onRule, Consumer<Refusal> onRefusal, Consumer<Decline> onDecline);
}
