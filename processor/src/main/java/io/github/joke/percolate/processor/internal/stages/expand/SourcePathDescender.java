package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.AccessPath;
import io.github.joke.percolate.processor.internal.graph.AddValue;
import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.PortBinding;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.SourceLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.Directive;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static java.util.Comparator.comparingInt;
import static java.util.stream.Collectors.toUnmodifiableList;

// Materialises a directive's source-path leaf by forward, target-bound descent (design D1/D2 of change forward-
// target-bound-accessor-descent, decomposed out of ExpandStage.Driver by decompose-engine-stages): the scope-
// input root LEAF is created, then each further segment's accessor is landed against the type of the Value
// landed for the previous segment, advancing to the leaf — over-emitting every matching accessor per segment
// (cost prunes later), with no typing pre-walk and no findFirst.
@RequiredArgsConstructor
final class SourcePathDescender {

    private final List<ExpansionStrategy> strategies;
    private final ResolveCtx resolveCtx;
    private final NullabilityResolver resolver;
    private final MapperGraph graph;
    private final Applier applier;
    private final OperationLander operationLander;
    private final SpecDeduplicator deduplicator;

    // The leaf source Value for a directive's source segments, or null when the path is empty or a segment resolves
    // no accessor. Idempotent through the dedup index, so re-deriving the same source path re-lands nothing new.
    // directive is the walked binding's own configuration (design D9) — not a per-segment one — threaded into every
    // segment's DescendView.
    @VisibleForTesting
    @Nullable
    Value pinnedSource(final Scope scope, final List<String> segments, final Optional<Directive> directive) {
        if (segments.isEmpty()) {
            return null;
        }
        var parent = materialiseRoot(scope, segments.get(0));
        for (var depth = 1; parent != null && depth < segments.size(); depth++) {
            parent = descendSegment(scope, parent, segments.subList(0, depth + 1), directive);
        }
        return parent;
    }

    // The element LEAF of a child scope, which stands for the source of a null-safe mapping.
    @VisibleForTesting
    Value element(final ChildScope child) {
        final var decl = child.getElementInput();
        return applier.apply(graph, new AddValue(child, decl.getLocation(), decl.getType(), decl.getNullness()));
    }

    // The scope-input root LEAF for the path's first segment, or null when no input declares it.
    @VisibleForTesting
    @Nullable
    Value materialiseRoot(final Scope scope, final String segment) {
        return scope.inputDecls()
                .filter(decl -> decl.getLocation().slotName().equals(segment))
                .findFirst()
                .map(decl -> applier.apply(
                        graph, new AddValue(scope, decl.getLocation(), decl.getType(), decl.getNullness())))
                .orElse(null);
    }

    // Lands every accessor that reads path's last segment off parent, returning the produced source Value at path —
    // the deduped child shared by equal-typed accessors, else that of the cheapest accessor. null when no accessor
    // resolves the segment.
    @VisibleForTesting
    @Nullable
    Value descendSegment(
            final Scope scope, final Value parent, final List<String> path, final Optional<Directive> directive) {
        final var demand =
                new DescendView(parent.getType(), parent.getNullness(), path.get(path.size() - 1), directive, resolver);
        final var childLoc = new SourceLocation(new AccessPath(List.copyOf(path)));
        Value child = null;
        for (final var spec : cheapestFirst(deduplicator.dedup(descend(demand, resolveCtx)))) {
            final var ports = List.of(new PortBinding(spec.getPorts().get(0), operationLander.reuse(parent)));
            final var output = new AddValue(scope, childLoc, spec.getOutputType(), spec.getOutputNullness());
            final var operation = operationLander.landOperation(spec, ports, output);
            if (child == null) {
                child = graph.outputOf(operation).orElse(null);
            }
        }
        return child;
    }

    // Accessors of one segment can have different types, but the descent continues with only one of them. It is
    // the one with the lowest weight, and not the one that is asked first.
    @VisibleForTesting
    List<OperationSpec> cheapestFirst(final List<OperationSpec> specs) {
        return specs.stream().sorted(comparingInt(OperationSpec::getWeight)).collect(toUnmodifiableList());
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
