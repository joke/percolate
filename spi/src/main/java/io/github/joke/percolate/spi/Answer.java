package io.github.joke.percolate.spi;

import java.util.function.Consumer;

/** What a strategy says about a goal: a {@link Rule} that reaches it, or a {@link Refusal} that states why not. */
public abstract class Answer {

    Answer() {}

    /** Gives this answer to the consumer of its kind. */
    public abstract void match(Consumer<Rule> onRule, Consumer<Refusal> onRefusal);
}
