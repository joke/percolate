package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.conversion.Refusal;
import lombok.Getter;

// How ResolveCtx#textForm refuses the goal of the strategy that asks. It does not return, so no strategy can forget the
// refusal. Answers catches it, so it is no failure of a strategy. A different extension that asks, or code that is
// rendered after the search, gets the failure of an extension with this message.
@Getter
final class TwoTextFormsException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient Refusal refusal;

    TwoTextFormsException(final String message, final Refusal refusal) {
        super(message);
        this.refusal = refusal;
    }
}
