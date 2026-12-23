package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.Ambiguity;
import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.MethodCandidate;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.internal.graph.ExtractedPlan.extract;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Collectors.joining;

// Reports each value of the selected plan that the cost does not decide (design D5 of change select-by-cost-only).
// Only the author knows which route is correct, so percolate does not select one.
//
// The error is transient, as an unrealised plan is: a later round can add the members that give a cheaper route. Its
// position is then the mapper type, thus the text names the method and the target.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateAmbiguityStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var graph = ctx.getGraph();
        if (graph == null || ctx.hasErrors()) {
            return;
        }
        extract(graph).ambiguities().stream()
                .map(ambiguity -> message(graph, ambiguity))
                .distinct()
                .forEach(message -> ctx.report(error(none(), message)));
    }

    @VisibleForTesting
    String message(final MapperGraph graph, final Ambiguity ambiguity) {
        final var value = ambiguity.getValue();
        return "ambiguous conversion to " + value.type() + " for " + place(graph, value) + " in "
                + methodScope(value.getScope()).encode() + ": "
                + ambiguity.getProducers().stream().map(this::route).sorted().collect(joining(" and "))
                + " have the same cost. Remove one of them, or add a method that does the whole conversion in one step";
    }

    // The target as the author wrote it. A value in a child scope is an element of the target that the owner makes.
    @VisibleForTesting
    String place(final MapperGraph graph, final Value value) {
        if (value.getScope() instanceof ChildScope) {
            final var owner = ((ChildScope) value.getScope()).getOwner();
            return "an element of " + place(graph, graph.outputOf(owner).orElseThrow());
        }
        if (!(value.getLoc() instanceof TargetLocation)) {
            return "the source '" + value.getLoc().slotName() + "'";
        }
        final var path = ((TargetLocation) value.getLoc()).getPath().declared().toString();
        return path.isEmpty() ? "the return value" : "the target '" + path + "'";
    }

    @VisibleForTesting
    String route(final Operation operation) {
        return "'" + operation.getCallTarget().map(this::methodName).orElseGet(operation::getLabel) + "'";
    }

    @VisibleForTesting
    String methodName(final MethodCandidate callTarget) {
        final var method = callTarget.getMethod().getMethod();
        return method.getEnclosingElement() + "." + method;
    }

    @VisibleForTesting
    Scope methodScope(final Scope scope) {
        return scope instanceof ChildScope
                ? methodScope(((ChildScope) scope).getOwner().getScope())
                : scope;
    }
}
