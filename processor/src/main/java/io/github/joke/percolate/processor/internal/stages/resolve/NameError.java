package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.Subject;
import lombok.Value;

// What is wrong with one declaration of a method, and where.
@Value
class NameError {
    Subject subject;
    String message;
}
