package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.AddOperation;
import io.github.joke.percolate.processor.internal.graph.AddValue;
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl;
import io.github.joke.percolate.processor.internal.graph.Location;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.PortBinding;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.OperationSpec;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;

// Constructs and applies one AddOperation (design D6/D9 of change target-driven-engine, decomposed out of
// ExpandStage.Driver by decompose-engine-stages): the single AddOperation-construction primitive behind both
// the producer-landing and accessor-descent walks, plus the tiny AddValue conversions (.outputOf/.reuse) both
// walks share to name an existing Value in a delta.
@RequiredArgsConstructor
final class OperationLander {

    private final MapperGraph graph;
    private final Applier applier;

    // Builds and applies the AddOperation for spec bound by ports, producing output.
    @VisibleForTesting
    Operation landOperation(final OperationSpec spec, final List<PortBinding> ports, final AddValue output) {
        return apply(new AddOperation(
                spec.getLabel(),
                spec.getCodegen(),
                weightOf(spec, output),
                spec.isPartial(),
                ports,
                output,
                spec.getChildScope()
                        .map(child -> new ChildScopeDecl(
                                child.getElementIn(),
                                child.getElementInNullness(),
                                child.getElementOut(),
                                child.getElementOutNullness(),
                                child.isOwnerBinding())),
                spec.getConsumed(),
                spec.getMemberRequests(),
                spec.getCallTarget()));
    }

    // A conversion of an argument can get an absent value, so it costs slightly more than the same conversion of the
    // result: an operation with an argument, such as a default, then runs as early as possible. An operation without a
    // weight converts nothing.
    @VisibleForTesting
    int weightOf(final OperationSpec spec, final AddValue output) {
        return spec.getWeight() > NOOP && isArgument(output.getLocation())
                ? spec.getWeight() + TIE_BREAK
                : spec.getWeight();
    }

    @VisibleForTesting
    boolean isArgument(final Location location) {
        return location instanceof TargetLocation
                && ((TargetLocation) location).getPath().isArgument();
    }

    // Applies delta, landing its Operation vertex and port/output edges atomically.
    @VisibleForTesting
    Operation apply(final AddOperation delta) {
        return applier.apply(graph, delta);
    }

    // Names value as an operation's output, by its existing identity key.
    @VisibleForTesting
    AddValue outputOf(final Value value) {
        return new AddValue(value.getScope(), value.getLoc(), value.getType(), value.getNullness());
    }

    // Names value as a port's feeding source, by its existing identity key.
    @VisibleForTesting
    AddValue reuse(final Value value) {
        return new AddValue(value.getScope(), value.getLoc(), value.getType(), value.getNullness());
    }
}
