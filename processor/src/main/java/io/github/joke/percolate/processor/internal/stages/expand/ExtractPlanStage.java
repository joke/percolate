package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.CostSettler;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;

// Selects the cheapest rule of each goal, one time. Every later stage reads it from the goals, so that validation,
// debug
// output and code generation cannot see different plans.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ExtractPlanStage implements Stage {

    private final CostSettler settler;

    @Override
    public void run(final MapperContext ctx) {
        settler.settle(ctx.getGoals());
    }
}
