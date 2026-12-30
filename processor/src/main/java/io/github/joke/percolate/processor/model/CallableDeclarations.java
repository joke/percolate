package io.github.joke.percolate.processor.model;

import java.util.List;
import lombok.Value;

// What the readers declare about a method that percolate generates or can call.
@Value
public class CallableDeclarations {
    List<ScopeInputOverride> scopeInputs;

    // Whether only a mapping that names the method calls it.
    boolean onlyByName;
}
