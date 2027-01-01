package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.method.MethodCandidate;
import lombok.Value;

// Where a called method comes from. Of two methods with the same parameter types, the earlier one wins.
@Value(staticConstructor = "of")
public class Origin {

    MethodCandidate call;

    // The position in uses of the called type, or 0 for the mapper itself.
    public int position() {
        final var receiver = call.getReceiver();
        return receiver instanceof FieldReceiver ? ((FieldReceiver) receiver).getPosition() : 0;
    }
}
