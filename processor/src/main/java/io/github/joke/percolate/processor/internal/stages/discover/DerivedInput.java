package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.spi.directive.DirectiveInput;
import lombok.Value;

// A derived option and the target that it is for.
@Value
class DerivedInput {
    String target;
    DirectiveInput input;
}
