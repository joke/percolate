package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.Refusal;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.internal.graph.ExtractedPlan.extract;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.lang.String.format;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Explains each return root without a plan (design D9 of change make-nullness-explicit). It searches all unreachable
// routes of the root, also in child scopes, and reports the refusals of the nearest value that has one, each at its own
// Subject. Two equal texts are one error.
//
// A fallback refusal counts only if there is no other one, and only at the location of the closest miss: a refused
// self-call does not explain why a member has no producer. Without a refusal, the generic "no plan" error names the
// closest miss.
//
// The errors are transient, because a later round (e.g. Lombok interop) can still realise the mapper. After a different
// error nothing is reported here.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class RealisationDiagnosticsStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var graph = ctx.getGraph();
        if (graph == null || ctx.hasErrors()) {
            return;
        }
        final var plan = extract(graph);
        graph.returnRoots().filter(root -> !plan.reachable(root)).forEach(root -> report(ctx, graph, plan, root));
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final MapperGraph graph, final ExtractedPlan plan, final Value root) {
        final var miss = closestMiss(graph, plan, root);
        final var refusals = nearestRefusals(unreachableFrom(graph, plan, root), miss);
        if (refusals.isEmpty()) {
            ctx.report(error(none(), genericMessage(root, miss)));
            return;
        }
        final var reported = new LinkedHashSet<String>();
        refusals.stream()
                .filter(refusal -> reported.add(refusal.getMessage()))
                .forEach(refusal -> ctx.report(error(refusal.getSubject(), refusal.getMessage())));
    }

    @VisibleForTesting
    String genericMessage(final Value root, final Value miss) {
        return format(
                "no plan for %s: %s has no producer in the graph. Likely missing: a @Map-annotated method whose source produces %s",
                label(root), label(miss), typeName(miss));
    }

    // The refusals of the first of the values that has one. A fallback is the second choice, and only at the location
    // of the miss.
    @VisibleForTesting
    List<Refusal> nearestRefusals(final List<Value> values, final Value miss) {
        return firstRefusals(values.stream(), not(Refusal::isFallback))
                .or(() -> firstRefusals(
                        values.stream().filter(value -> value.getLoc().equals(miss.getLoc())), Refusal::isFallback))
                .orElseGet(List::of);
    }

    @VisibleForTesting
    Optional<List<Refusal>> firstRefusals(final Stream<Value> values, final Predicate<Refusal> selected) {
        return values.map(value ->
                        value.getInadmissible().stream().filter(selected).collect(toUnmodifiableList()))
                .filter(not(List::isEmpty))
                .findFirst();
    }

    // Every value without a plan that root needs on some route, nearest first.
    @VisibleForTesting
    List<Value> unreachableFrom(final MapperGraph graph, final ExtractedPlan plan, final Value root) {
        final var found = new LinkedHashSet<Value>(Set.of(root));
        final var pending = new ArrayDeque<Value>(found);
        while (!pending.isEmpty()) {
            graph.producersOf(pending.remove())
                    .flatMap(producer -> inputsOf(graph, producer))
                    .filter(value -> !plan.reachable(value))
                    .filter(found::add)
                    .forEach(pending::add);
        }
        return List.copyOf(found);
    }

    // What operation needs: the value of each port, and the return root of its child scope.
    @VisibleForTesting
    Stream<Value> inputsOf(final MapperGraph graph, final Operation operation) {
        return concat(
                graph.portSourcesOf(operation), operation.getChildScope().map(ChildScope::getReturnRoot).stream());
    }

    // Descends the first unreachable port chain from value to the demand with no reachable producer. A cycle ends at
    // the demand that it revisits.
    @VisibleForTesting
    Value closestMiss(final MapperGraph graph, final ExtractedPlan plan, final Value value) {
        final var seen = new HashSet<Value>();
        var miss = value;
        var next = nextUnsatisfied(graph, plan, miss);
        while (seen.add(miss) && next.isPresent()) {
            miss = next.get();
            next = nextUnsatisfied(graph, plan, miss);
        }
        return miss;
    }

    // The unsatisfied port feeding current's unreachable producer, or empty when current is the miss.
    @VisibleForTesting
    Optional<Value> nextUnsatisfied(final MapperGraph graph, final ExtractedPlan plan, final Value current) {
        final var producer =
                graph.producersOf(current).filter(op -> !plan.reachable(op)).findFirst();
        return producer.isEmpty() ? Optional.empty() : firstUnsatisfiedPort(graph, plan, producer.get());
    }

    @VisibleForTesting
    Optional<Value> firstUnsatisfiedPort(final MapperGraph graph, final ExtractedPlan plan, final Operation operation) {
        return graph.portSourcesOf(operation)
                .filter(source -> !plan.reachable(source))
                .findFirst();
    }

    @VisibleForTesting
    String label(final Value value) {
        if (value.getLoc() instanceof TargetLocation) {
            return "tgt[" + ((TargetLocation) value.getLoc()).getPath().declared() + "]";
        }
        return value.id();
    }

    @VisibleForTesting
    String typeName(final Value value) {
        return value.getType().map(TypeMirror::toString).orElse("?");
    }
}
