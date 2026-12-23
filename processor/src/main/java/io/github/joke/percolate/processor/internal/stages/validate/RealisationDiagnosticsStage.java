package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.Refusal;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.internal.graph.ExtractedPlan.extract;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.lang.String.format;
import static java.util.function.Predicate.not;
import static java.util.stream.IntStream.range;

// Walks unsatisfied demands and records the closest miss (design D11): for each return-root Value left
// unreachable (infinite extraction cost), it descends the deepest unreachable port chain to the demand with no
// producer. When that demand, or the demand that it is an intermediate of, carries Value#getInadmissible() refusals
// (design D2 of change decouple-engine-from-strategy-semantics), each is reported at its own Subject in place of the
// generic message, deduplicated
// only when byte-identical; otherwise the generic transient "no plan" Diagnostic is recorded (design D14) —
// transient because a later round (e.g. Lombok interop) may still realise the mapper. A targeted earlier
// diagnostic already explains an unreachable binding, so once the mapper already has an error nothing is
// recorded here.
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
        final var chain = missChain(graph, plan, root);
        final var refusals = refusalsAtMiss(chain);
        if (refusals.isEmpty()) {
            ctx.report(error(none(), genericMessage(root, chain.get(chain.size() - 1))));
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

    // The refusals of the miss, or else of the nearest demand that the miss is an intermediate of: a conversion mints
    // its intermediates at the location of its demand, and the reason can be known only for the demand itself.
    @VisibleForTesting
    List<Refusal> refusalsAtMiss(final List<Value> chain) {
        final var miss = chain.get(chain.size() - 1);
        return range(0, chain.size())
                .mapToObj(i -> chain.get(chain.size() - 1 - i))
                .takeWhile(value -> value.getLoc().equals(miss.getLoc()))
                .map(Value::getInadmissible)
                .filter(not(List::isEmpty))
                .findFirst()
                .orElseGet(List::of);
    }

    // Descends the first unreachable port chain from value to the demand with no reachable producer, which is the last.
    // A cycle ends at the demand that it revisits.
    @VisibleForTesting
    List<Value> missChain(final MapperGraph graph, final ExtractedPlan plan, final Value value) {
        final var chain = new ArrayList<Value>();
        chain.add(value);
        var next = nextUnsatisfied(graph, plan, value);
        while (next.isPresent() && !chain.contains(next.get())) {
            chain.add(next.get());
            next = nextUnsatisfied(graph, plan, next.get());
        }
        next.ifPresent(chain::add);
        return chain;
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
