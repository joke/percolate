package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.AccessPath;
import io.github.joke.percolate.processor.internal.graph.AddValue;
import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.PortBinding;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.SourceLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.Directive;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// Materialises the leaves of a directive's source path by forward, target-bound descent (design D1/D2 of change
// forward-target-bound-accessor-descent, decomposed out of ExpandStage.Driver by decompose-engine-stages): the scope-
// input root LEAF is created, then the accessors of each further segment are landed against the type of each Value
// landed for the previous segment. A segment can have accessors with different types, so a path can have several leaves
// (design D11 of change element-nullness). The cost of the complete plan decides, with no typing pre-walk and no
// findFirst.
@RequiredArgsConstructor
final class SourcePathDescender {

    private final List<ExpansionStrategy> strategies;
    private final ResolveCtx resolveCtx;
    private final MapperGraph graph;
    private final Applier applier;
    private final OperationLander operationLander;
    private final SpecDeduplicator deduplicator;

    // The leaf source Values for a directive's source segments, one for each different type use. Empty when the path is
    // empty or no accessor resolves a segment. Idempotent through the dedup index, so re-deriving the same source path
    // re-lands nothing new. directive is the walked binding's own configuration (design D9) — not a per-segment one —
    // threaded into every segment's DescendView.
    @VisibleForTesting
    List<Value> leaves(final Scope scope, final List<String> segments, final Optional<Directive> directive) {
        if (segments.isEmpty()) {
            return List.of();
        }
        var parents = materialiseRoot(scope, segments.get(0)).stream().collect(toUnmodifiableList());
        for (var depth = 1; depth < segments.size(); depth++) {
            parents = descendAll(scope, parents, segments.subList(0, depth + 1), directive);
        }
        return parents;
    }

    // The different Values at path, read from each of parents.
    @VisibleForTesting
    List<Value> descendAll(
            final Scope scope,
            final List<Value> parents,
            final List<String> path,
            final Optional<Directive> directive) {
        return parents.stream()
                .flatMap(parent -> descendSegment(scope, parent, path, directive))
                .distinct()
                .collect(toUnmodifiableList());
    }

    // The element LEAF of a child scope, which stands for the source of a null-safe mapping.
    @VisibleForTesting
    Value element(final ChildScope child) {
        final var decl = child.getElementInput();
        return applier.apply(graph, new AddValue(child, decl.getLocation(), decl.getUse()));
    }

    // The scope-input root LEAF for the path's first segment, or empty when no input declares it.
    @VisibleForTesting
    Optional<Value> materialiseRoot(final Scope scope, final String segment) {
        return scope.inputDecls()
                .filter(decl -> decl.getLocation().slotName().equals(segment))
                .findFirst()
                .map(decl -> applier.apply(graph, new AddValue(scope, decl.getLocation(), decl.getUse())));
    }

    // Lands every accessor that reads path's last segment off parent, returning the source Value that each of them
    // produces. Accessors with an equal type use share one Value.
    @VisibleForTesting
    Stream<Value> descendSegment(
            final Scope scope, final Value parent, final List<String> path, final Optional<Directive> directive) {
        final var demand = new DescendView(parent.getUse(), path.get(path.size() - 1), directive);
        final var childLoc = new SourceLocation(new AccessPath(List.copyOf(path)));
        return deduplicator.dedup(descend(demand, resolveCtx)).stream()
                .map(spec -> land(spec, parent, new AddValue(scope, childLoc, spec.getOutput())))
                .flatMap(Optional::stream);
    }

    @VisibleForTesting
    Optional<Value> land(final OperationSpec accessor, final Value parent, final AddValue output) {
        final var ports = List.of(new PortBinding(accessor.getPorts().get(0), operationLander.reuse(parent)));
        return graph.outputOf(operationLander.landOperation(accessor, ports, output));
    }

    // Every production an accessor offers for demand. No accessor in the repo refuses today (design D9): a decline
    // is always silence, so a descend refusal — were one ever authored — is dropped here rather than anchored, for
    // want of a materialised demanded Value to record it against.
    @VisibleForTesting
    List<OperationSpec> descend(final DescendView demand, final ResolveCtx ctx) {
        return strategies.stream()
                .flatMap(strategy -> strategy.descend(demand, ctx))
                .filter(Offer.Production.class::isInstance)
                .map(Offer.Production.class::cast)
                .map(Offer.Production::getSpec)
                .collect(toUnmodifiableList());
    }
}
