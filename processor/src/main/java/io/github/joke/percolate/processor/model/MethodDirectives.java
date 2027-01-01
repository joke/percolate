package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Value;

import static io.github.joke.percolate.processor.model.UnmappedLevels.DEFAULTS;

// One method's raw, un-validated io.github.joke.percolate.spi.directive.DirectiveSink recordings (design D7 of change
// decouple-engine-from-strategy-semantics) — every reader's bind/input/reject call, merged — and the scope inputs
// from io.github.joke.percolate.spi.directive.CallableSink.scopeInput (design D5 of change
// move-shared-decisions-into-engine),
// before the duplicate-target and source-root rules diagnose and the binding tree is built (see BindingTree).
@Value
@AllArgsConstructor
public class MethodDirectives {
    ResolvedMethod method;
    List<Bind> binds;
    Map<String, List<DirectiveInput>> inputsByTarget;
    List<ScopeInputOverride> scopeInputOverrides;
    List<IgnoredPath> ignoredTargets;

    // The named method of each target path that declares one.
    Map<String, NamedMethod> methods;

    // The branches of the return value, in the order of their declaration.
    List<DirectiveInput> branches;

    // The mappings of equal names.
    List<Fill> fills;

    // The paths of the sources that the author leaves out on purpose.
    List<IgnoredPath> ignoredSources;

    // How unmapped properties of this method are reported.
    UnmappedLevels levels;

    public MethodDirectives(
            final ResolvedMethod method,
            final List<Bind> binds,
            final Map<String, List<DirectiveInput>> inputsByTarget,
            final List<ScopeInputOverride> scopeInputOverrides,
            final List<IgnoredPath> ignoredTargets) {
        this(method, binds, inputsByTarget, scopeInputOverrides, ignoredTargets, Map.of(), List.of(), List.of());
    }

    public MethodDirectives(
            final ResolvedMethod method,
            final List<Bind> binds,
            final Map<String, List<DirectiveInput>> inputsByTarget,
            final List<ScopeInputOverride> scopeInputOverrides,
            final List<IgnoredPath> ignoredTargets,
            final Map<String, NamedMethod> methods,
            final List<DirectiveInput> branches,
            final List<Fill> fills) {
        this(
                method,
                binds,
                inputsByTarget,
                scopeInputOverrides,
                ignoredTargets,
                methods,
                branches,
                fills,
                List.of(),
                DEFAULTS);
    }
}
