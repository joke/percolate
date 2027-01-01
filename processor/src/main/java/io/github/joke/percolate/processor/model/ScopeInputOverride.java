package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.directive.Visibility;
import javax.lang.model.element.VariableElement;
import lombok.Value;

// One io.github.joke.percolate.spi.directive.CallableSink.scopeInput call recorded by a reader (design D5 of change
// move-shared-decisions-into-engine): the published name and Visibility for a parameter of a method that percolate
// generates or can call, overriding the engine's own default (the parameter's simple name, Visibility.LOCAL).
@Value
public class ScopeInputOverride {
    VariableElement parameter;
    String name;
    Visibility visibility;
}
