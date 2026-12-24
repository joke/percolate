package io.github.joke.percolate.processor.internal.graph;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Collections.newSetFromMap;
import static java.util.Collections.unmodifiableList;
import static lombok.AccessLevel.PRIVATE;

// The read-only extracted plan: a single chosenProducer per in-plan Value, selected only by the lowest Cost that
// CostSettler found. If more than one producer has it, the plan reports an ambiguity. cost(Value) is the minimum over
// its producers, and the cost of an Operation is its own Cost plus
// the costs of its port Values and of its child return-root. Totality dominates weight by construction, so a partial
// producer is chosen only when no total one is reachable. There is no separate satisfaction pass: a vertex is reachable
// iff its cost is finite. Losing producers remain in the underlying graph, unselected; this view never mutates it.
// IdentityHashMap is the point: the plan is keyed by vertex instance identity, not value equality.
@RequiredArgsConstructor(access = PRIVATE)
@SuppressWarnings({"PMD.UseConcurrentHashMap", "IdentityHashMapUsage"})
public final class ExtractedPlan {

    @Getter
    private final MapperGraph graph;

    private final CostSettler costs;

    private final Map<Value, Operation> chosen = new IdentityHashMap<>();

    private final Set<Operation> producers = newSetFromMap(new IdentityHashMap<>());

    private final List<Ambiguity> ties = new ArrayList<>();

    // Extracts the plan, rooted at every reachable seeded method return root (the graph's recorded roots, not every
    // Value at the empty-path location). Child element plans flow from there through .walk's child-scope recursion,
    // so a same-location conversion way-point (a Stream<E> minted while producing a List<E> root) participates only
    // as a producer's port, never as an independent root.
    public static ExtractedPlan extract(final MapperGraph graph) {
        final var costs = new CostSettler(graph);
        costs.settle();
        final var plan = new ExtractedPlan(graph, costs);
        graph.returnRoots().forEach(plan::walk);
        return plan;
    }

    // The chosen producer of value in the plan, or empty when it is a leaf (a supply root).
    public Optional<Operation> chosenProducer(final Value value) {
        return Optional.ofNullable(chosen.get(value));
    }

    // Whether vertex is a Value that the plan produces, or the Operation that it chose for one. A leaf is neither.
    public boolean contains(final GraphVertex vertex) {
        return vertex instanceof Value ? chosen.containsKey(vertex) : producers.contains(vertex);
    }

    // The Values of the plan that the cost does not decide, each one time, in the order of the plan.
    public List<Ambiguity> ambiguities() {
        return unmodifiableList(ties);
    }

    // Whether vertex is producible: its extraction Cost is finite. Replaces the stored SAT bit.
    public boolean reachable(final GraphVertex vertex) {
        return costs.costOf(vertex).isReachable();
    }

    // The extraction Cost of value (finite ⇒ reachable).
    public Cost cost(final Value value) {
        return costs.costOf(value);
    }

    // Adds value and everything that its cheapest producer needs to the plan. A leaf and an unreachable value have no
    // producer.
    @VisibleForTesting
    void walk(final Value value) {
        final var producer = costs.producerOf(value);
        if (producer.isEmpty() || chosen.putIfAbsent(value, producer.get()) != null) {
            return;
        }
        producers.add(producer.get());
        Optional.of(costs.cheapestProducersOf(value))
                .filter(cheapest -> cheapest.size() > 1)
                .ifPresent(cheapest -> ties.add(new Ambiguity(value, cheapest)));
        graph.inputsOf(producer.get()).forEach(this::walk);
    }
}
