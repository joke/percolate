package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

// What a derivation collects: the derived declarations, and why some of the first method have none.
@Getter
class Derived {
    private final List<Bind> binds = new ArrayList<>();
    private final List<DerivedInput> inputs = new ArrayList<>();
    private final List<Fill> fills = new ArrayList<>();
    private final List<IgnoredPath> ignored = new ArrayList<>();
    private final List<DirectiveInput> branches = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
}
