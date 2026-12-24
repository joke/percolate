package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Directive;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;

// The myopic ProduceDemand the driver hands a producer strategy for one unsatisfied Value (design D9). It
// exposes only local decision context — the demanded type and nullness, the in-effect @Map Directive, the
// declared-children goal set and the words for the declared target — and no graph
// or engine handle. It carries no candidate snapshot: the engine sources every input port (design D1).
@RequiredArgsConstructor
// each field backs the ProduceDemand accessor of the same name; this is a deliberate myopic data-carrier adapter
@SuppressWarnings({"PMD.AvoidFieldNameMatchingMethodName", "PMD.DataClass"})
final class DemandView implements ProduceDemand {

    private final TypeUse target;
    private final Optional<TypeUse> source;
    private final Optional<Directive> directive;
    private final Set<String> declaredChildren;
    private final Optional<String> declaredTarget;
    private final boolean element;

    @Override
    public TypeUse target() {
        return target;
    }

    @Override
    public Optional<TypeUse> source() {
        return source;
    }

    @Override
    public Optional<Directive> directive() {
        return directive;
    }

    @Override
    public Set<String> declaredChildren() {
        return declaredChildren;
    }

    @Override
    public Optional<String> declaredTarget() {
        return declaredTarget;
    }

    @Override
    public boolean isElement() {
        return element;
    }
}
