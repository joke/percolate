package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Extension;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// The cause of an error in the code of a step: the extension that gave the step.
@Getter
@RequiredArgsConstructor
public final class StepOrigin extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Class<? extends Extension> extension;
}
