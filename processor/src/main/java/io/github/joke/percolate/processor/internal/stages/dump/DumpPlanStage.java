package io.github.joke.percolate.processor.internal.stages.dump;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;

// The plan view: only the selected rules.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DumpPlanStage implements Stage {

    private final GraphDumpWriter writer;

    @Override
    public void run(final MapperContext ctx) {
        final var files =
                writer.render(ctx, "plan", rule -> rule.equals(rule.getGoal().getWinner()));
        writer.write(ctx.getMapperType(), files).forEach(ctx::report);
    }
}
