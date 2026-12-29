package io.github.joke.percolate.processor.internal.stages;

// Stops the stages for one mapper after an error that leaves its data incomplete. The error is recorded before.
public final class MapperStopped extends RuntimeException {

    private static final long serialVersionUID = 1L;
}
