package io.github.joke.percolate.processor.internal.graph;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Cost.INFINITE;
import static io.github.joke.percolate.processor.internal.graph.Cost.ZERO;
import static io.github.joke.percolate.processor.internal.graph.Cost.finite;
import static io.github.joke.percolate.processor.internal.graph.Location.Role.LEAF;
import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Finds the cheapest cost and the cheapest producer of each Value (design D7 of change select-by-cost-only), with
// the algorithm of Dijkstra for operations with more than one input (Knuth, 1977). It starts at the leaves and at the
// operations without an input, and always settles the value with the lowest open cost. An operation gets its cost when
// all its inputs are settled. The result does not depend on a reading order and is correct for cycles, because an
// additional operation never makes a plan cheaper. A vertex that is never settled is unreachable.
// IdentityHashMap is the point: every map here is keyed by vertex instance identity, not value equality.
@RequiredArgsConstructor
@SuppressWarnings({"PMD.UseConcurrentHashMap", "IdentityHashMapUsage"})
final class CostSettler {

    private final MapperGraph graph;

    private final Map<Value, Cost> valueCost = new IdentityHashMap<>();

    private final Map<Operation, Cost> operationCost = new IdentityHashMap<>();

    private final Map<Value, Operation> producers = new IdentityHashMap<>();

    private final Queue<Route> open = new PriorityQueue<>(comparing(Route::getCost));

    @VisibleForTesting
    void settle() {
        graph.values()
                .filter(value -> value.getLoc().role() == LEAF)
                .forEach(leaf -> open.add(new Route(leaf, ZERO, Optional.empty())));
        graph.operations().filter(this::isReady).forEach(this::offer);
        while (!open.isEmpty()) {
            settle(open.remove());
        }
    }

    // The first route that reaches a value is its cheapest one; each later route is ignored.
    @VisibleForTesting
    void settle(final Route route) {
        if (valueCost.putIfAbsent(route.getValue(), route.getCost()) != null) {
            return;
        }
        route.getProducer().ifPresent(producer -> producers.put(route.getValue(), producer));
        graph.consumersOf(route.getValue()).filter(this::isReady).forEach(this::offer);
    }

    // Whether operation has no cost yet, but each of its inputs has.
    @VisibleForTesting
    boolean isReady(final Operation operation) {
        return !operationCost.containsKey(operation) && inputsOf(operation).allMatch(valueCost::containsKey);
    }

    // An operation that uses one value two times pays for it two times.
    @VisibleForTesting
    void offer(final Operation operation) {
        final var own = finite(operation.isPartial() ? 1 : 0, operation.getWeight(), operation.origin());
        final var cost = inputsOf(operation).map(this::costOf).reduce(own, Cost::plus);
        operationCost.put(operation, cost);
        graph.outputOf(operation).ifPresent(output -> open.add(new Route(output, cost, Optional.of(operation))));
    }

    // The values that operation needs: its port sources, and the result of its child scope.
    @VisibleForTesting
    Stream<Value> inputsOf(final Operation operation) {
        return concat(
                graph.portSourcesOf(operation), operation.getChildScope().map(ChildScope::getReturnRoot).stream());
    }

    @VisibleForTesting
    Cost costOf(final GraphVertex vertex) {
        return vertex instanceof Value
                ? valueCost.getOrDefault(vertex, INFINITE)
                : operationCost.getOrDefault(vertex, INFINITE);
    }

    // The cheapest producer of value, or empty for a leaf and for an unreachable value.
    @VisibleForTesting
    Optional<Operation> producerOf(final Value value) {
        return Optional.ofNullable(producers.get(value));
    }

    // Each producer that gives value its lowest cost. A producer whose own cheapest plan needs value is no alternative:
    // it can have the same cost only through a cycle without a weight.
    @VisibleForTesting
    List<Operation> cheapestProducersOf(final Value value) {
        return graph.producersOf(value)
                .filter(producer ->
                        costOf(producer).isReachable() && costOf(producer).equals(costOf(value)))
                .filter(producer -> !valuesBehind(producer).contains(value))
                .collect(toUnmodifiableList());
    }

    // Every value in the cheapest plan of operation.
    @VisibleForTesting
    Set<Value> valuesBehind(final Operation operation) {
        final var behind = new HashSet<Value>();
        final var next = new ArrayDeque<Value>();
        inputsOf(operation).forEach(next::add);
        while (!next.isEmpty()) {
            final var value = next.remove();
            if (behind.add(value)) {
                producerOf(value).ifPresent(producer -> inputsOf(producer).forEach(next::add));
            }
        }
        return behind;
    }

    // One way to reach a value; a leaf has no producer.
    @lombok.Value
    static class Route {
        Value value;
        Cost cost;
        Optional<Operation> producer;
    }
}
