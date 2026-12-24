package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.processor.internal.graph.ExtractedPlan.extract;

// Selects the plan of the expanded graph, one time. Every later stage reads it from the context, so that validation,
// debug output and code generation cannot see different plans.
@NoArgsConstructor(onConstructor_ = @Inject)
public final class ExtractPlanStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var graph = ctx.getGraph();
        if (graph != null) {
            ctx.setPlan(extract(graph));
        }
    }
}
