package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.spi.DirectiveInput;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

// What a derivation collects: the derived declarations, and why some of the first method have none.
@Value
class Derived {
    List<Bind> binds = new ArrayList<>();
    Map<String, List<DirectiveInput>> inputs = new LinkedHashMap<>();
    List<Fill> fills = new ArrayList<>();
    List<IgnoredPath> ignored = new ArrayList<>();
    List<String> errors = new ArrayList<>();
}
