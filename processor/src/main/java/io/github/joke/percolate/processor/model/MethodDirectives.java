package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ResolvedMethod;
import java.util.List;
import java.util.Map;
import lombok.Value;

// One method's raw, un-validated io.github.joke.percolate.spi.DirectiveSink recordings (design D7 of change
// decouple-engine-from-strategy-semantics) — every reader's bind/input/scopeInput/reject call, merged,
// before the duplicate-target and source-root rules diagnose and the binding tree is built (see BindingTree).
@Value
public class MethodDirectives {
    ResolvedMethod method;
    List<Bind> binds;
    Map<String, List<DirectiveInput>> inputsByTarget;
    List<ScopeInputOverride> scopeInputOverrides;
    List<UnsetPath> unsets;
}
