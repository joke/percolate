package io.github.joke.percolate.processor.internal.stages.dump;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;

// The full view: each goal, rule and refusal, with what no plan reaches in grey. It runs before the missing plans are
// reported, so that a mapper without a plan has this view too. It only renders: whether this round is the last one for
// the mapper is not known here, and a file can be written one time.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DumpFullGraphStage implements Stage {

    private final GraphDumpWriter writer;

    @Override
    public void run(final MapperContext ctx) {
        ctx.keepDebugFiles(writer.render(ctx, "full", rule -> true));
    }
}
