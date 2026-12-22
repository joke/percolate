package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.MethodScope;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ThisReceiver;
import jakarta.inject.Inject;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jgrapht.Graph;
import org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.internal.graph.ExtractedPlan.extract;
import static io.github.joke.percolate.processor.internal.graph.Location.Role.ACCESS;
import static io.github.joke.percolate.processor.internal.graph.Location.Role.LEAF;
import static io.github.joke.percolate.spi.Port.Selector.BY_NAME;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Collectors.joining;

// Reports generated methods that call each other without an end (design D2 of change refuse-endless-self-calls). The
// engine expands each method alone, so no landing rule can see a cycle between methods of different shapes. A call
// whose argument reads a part of the source through an accessor makes the input smaller, thus it closes no endless
// cycle and is no edge here. A method that calls itself is refused at landing (SelfCallConstraint).
//
// The error is transient, as an unrealised plan is: a later round can add the members that give a different plan.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateMethodCyclesStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var graph = ctx.getGraph();
        if (graph == null || ctx.hasErrors()) {
            return;
        }
        new KosarajuStrongConnectivityInspector<>(endlessCalls(graph, extract(graph)))
                .stronglyConnectedSets().stream()
                        .filter(methods -> methods.size() > 1)
                        .forEach(methods -> ctx.report(error(none(), message(methods))));
    }

    @VisibleForTesting
    String message(final Set<Scope> methods) {
        return methods.stream().map(Scope::encode).sorted().collect(joining(", "))
                + " call each other without an end, because no call reads a part of its source. Likely missing: a"
                + " conversion method for the element types";
    }

    // The generated methods, with an edge for each call in a winning plan that passes the whole source on.
    @VisibleForTesting
    Graph<Scope, DefaultEdge> endlessCalls(final MapperGraph graph, final ExtractedPlan plan) {
        final var calls = new DefaultDirectedGraph<Scope, DefaultEdge>(DefaultEdge.class);
        graph.returnRoots().map(Value::getScope).forEach(calls::addVertex);
        graph.operations()
                .filter(operation -> isChosen(graph, plan, operation))
                .filter(operation -> !readsPart(graph, plan, operation))
                .forEach(operation -> calledMethod(operation)
                        .filter(calls::containsVertex)
                        .ifPresent(callee -> calls.addEdge(methodScope(operation.getScope()), callee)));
        return calls;
    }

    @VisibleForTesting
    boolean isChosen(final MapperGraph graph, final ExtractedPlan plan, final Operation operation) {
        return graph.outputOf(operation)
                .flatMap(plan::chosenProducer)
                .filter(operation::equals)
                .isPresent();
    }

    // The scope of the mapper method that operation calls. Only a generated method has one in the graph.
    @VisibleForTesting
    Optional<Scope> calledMethod(final Operation operation) {
        return operation
                .getCallTarget()
                .filter(callTarget -> callTarget.getReceiver() instanceof ThisReceiver)
                .map(callTarget -> new MethodScope(callTarget.getMethod()));
    }

    @VisibleForTesting
    Scope methodScope(final Scope scope) {
        return scope instanceof ChildScope
                ? methodScope(((ChildScope) scope).getOwner().getScope())
                : scope;
    }

    // Whether an argument of operation comes from an accessor. An ambient value does not control the recursion, and a
    // value assembled from sub-targets is a new object, not a part of the source.
    @VisibleForTesting
    boolean readsPart(final MapperGraph graph, final ExtractedPlan plan, final Operation operation) {
        return operation.getPorts().stream()
                .filter(port -> port.getSelector() != BY_NAME && !port.isSubTarget())
                .map(Port::getName)
                .flatMap(name -> graph.portSource(operation, name).stream())
                .anyMatch(source -> isPart(graph, plan, source));
    }

    // Whether value comes from an accessor. An element is as large as the source of the operation that owns its scope.
    @VisibleForTesting
    boolean isPart(final MapperGraph graph, final ExtractedPlan plan, final Value value) {
        if (value.getLoc().role() == ACCESS) {
            return true;
        }
        if (value.getLoc().role() == LEAF) {
            return value.getScope() instanceof ChildScope
                    && readsPart(graph, plan, ((ChildScope) value.getScope()).getOwner());
        }
        return plan.chosenProducer(value)
                .filter(producer -> readsPart(graph, plan, producer))
                .isPresent();
    }
}
