package io.github.joke.percolate.spi.conversion;

/**
 * What a conversion says about a goal: a {@link ConversionStep} that reaches it, a {@link Refusal} or a
 * {@link Decline}.
 */
public abstract class ConversionAnswer extends Answer {

    ConversionAnswer() {
        super();
    }
}
