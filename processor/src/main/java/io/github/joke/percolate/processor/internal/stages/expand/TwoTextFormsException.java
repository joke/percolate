package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Refusal;
import lombok.Getter;

// How ResolveCtx#textForm refuses the goal of the strategy that asks. It does not return, so no strategy can forget the
// refusal. Answers catches it, so it never counts as a failure of the extension.
@Getter
final class TwoTextFormsException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient Refusal refusal;

    TwoTextFormsException(final Refusal refusal) {
        super("two text forms for one type");
        this.refusal = refusal;
    }
}
