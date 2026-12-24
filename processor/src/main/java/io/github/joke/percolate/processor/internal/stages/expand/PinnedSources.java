package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The source Values that the binding of a target declares: one for each different type use at the end of its source
// path (design D11 of change element-nullness), or none.
@RequiredArgsConstructor
final class PinnedSources {

    private final TargetProducer targetProducer;
    private final SourcePathDescender sourcePathDescender;

    // The target of a null-safe mapping stands on the element instead of the source path of its binding.
    @VisibleForTesting
    List<Value> of(final Value value) {
        final var scope = value.getScope();
        final var path = targetProducer.pinnedSourcePath(scope, ((TargetLocation) value.getLoc()).getPath());
        if (!path.isEmpty() && isNullSafeTarget(value)) {
            return List.of(sourcePathDescender.element((ChildScope) scope));
        }
        return sourcePathDescender.leaves(scope, path, targetProducer.pinnedDirective(value));
    }

    @VisibleForTesting
    boolean isNullSafeTarget(final Value value) {
        if (!(value.getScope() instanceof ChildScope)) {
            return false;
        }
        final var child = (ChildScope) value.getScope();
        return child.getNullSafeSource().isPresent()
                && child.getTarget().equals(((TargetLocation) value.getLoc()).getPath());
    }
}
