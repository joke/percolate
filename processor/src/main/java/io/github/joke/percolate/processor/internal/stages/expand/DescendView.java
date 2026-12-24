package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.DescendDemand;
import io.github.joke.percolate.spi.Directive;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

// The myopic DescendDemand the driver hands an accessor strategy for one source-path segment (design D2/D9):
// the concrete parent type and nullness read off the Value the previous segment landed, the single segment to
// resolve, the walked binding's in-effect @Map Directive (not a per-segment one) — no
// graph or engine handle, no candidate snapshot. The produced output type is the strategy's answer, so the
// parent is never punned as a targetType.
@RequiredArgsConstructor
// each field backs the DescendDemand accessor of the same name; a deliberate myopic data-carrier adapter
@SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
final class DescendView implements DescendDemand {

    private final TypeUse parent;
    private final String segment;
    private final Optional<Directive> directive;

    @Override
    public TypeUse parent() {
        return parent;
    }

    @Override
    public String segment() {
        return segment;
    }

    @Override
    public Optional<Directive> directive() {
        return directive;
    }
}
