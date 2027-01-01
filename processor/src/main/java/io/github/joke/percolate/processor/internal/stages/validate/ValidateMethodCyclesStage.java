package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.method.ThisReceiver;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.ExecutableElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jgrapht.Graph;
import org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.util.Comparator.comparing;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;

// Reports generated methods that call each other without an end. A call whose argument reads a part of the source makes
// the input smaller, thus it closes no endless cycle and is no edge here. A method that calls itself is refused already
// by the search.
//
// The error is transient, as a missing plan is: a later round can add the members that give a different plan.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateMethodCyclesStage implements Stage {

    private final PlanWalk walk;

    @Override
    public void run(final MapperContext ctx) {
        if (ctx.isMapperError()) {
            return;
        }
        new KosarajuStrongConnectivityInspector<>(endlessCalls(ctx.getPlans()))
                .stronglyConnectedSets().stream()
                        .filter(methods -> methods.size() > 1)
                        .forEach(methods -> ctx.report(error(subject(methods), message(methods, ctx.getPlans()))));
    }

    // The error stands at one of the methods, the same one in each compilation.
    @VisibleForTesting
    Subject subject(final Set<ExecutableElement> methods) {
        return Subjects.of(methods.stream().min(comparing(Object::toString)).orElseThrow(), null, null);
    }

    @VisibleForTesting
    String message(final Set<ExecutableElement> methods, final List<MethodPlan> plans) {
        return plans.stream()
                        .filter(plan -> methods.contains(plan.getMethod().getMethod()))
                        .map(MethodPlan::signature)
                        .sorted()
                        .collect(joining(", "))
                + " call each other without an end, because no call reads a part of its source. Likely missing: a"
                + " conversion method for the element types";
    }

    // The generated methods, with an edge for each call of a plan that passes the whole source on.
    @VisibleForTesting
    Graph<ExecutableElement, DefaultEdge> endlessCalls(final List<MethodPlan> plans) {
        final var calls = new DefaultDirectedGraph<ExecutableElement, DefaultEdge>(DefaultEdge.class);
        final var generated = plans.stream()
                .filter(plan -> plan.getRoot().isReached())
                .collect(toMap(plan -> plan.getMethod().getMethod(), identity()));
        generated.keySet().forEach(calls::addVertex);
        addCalls(calls, generated);
        return calls;
    }

    @VisibleForTesting
    void addCalls(
            final Graph<ExecutableElement, DefaultEdge> calls, final Map<ExecutableElement, MethodPlan> generated) {
        generated.forEach((method, plan) -> walk.chosen(plan, (goal, spot) -> callee(goal)
                .filter(generated::containsKey)
                .ifPresent(callee -> calls.addEdge(method, callee))));
    }

    // The method of the mapper that the winner of goal calls with the complete source.
    @VisibleForTesting
    Optional<ExecutableElement> callee(final GoalNode goal) {
        return goal.getGoal()
                .getCaller()
                .flatMap(caller ->
                        Objects.requireNonNull(goal.getWinner()).getRule().getCall())
                .filter(call -> call.getReceiver() instanceof ThisReceiver)
                .map(call -> call.getMethod().getMethod());
    }
}
