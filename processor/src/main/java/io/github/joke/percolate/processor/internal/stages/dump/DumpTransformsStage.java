package io.github.joke.percolate.processor.internal.stages.dump;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;

// Dumps the transforms view (reachable vertices only), one .transforms.dot file per scope.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DumpTransformsStage implements Stage {

    private final GraphDumpWriter writer;

    @Override
    public void run(final MapperContext ctx) {
        final var plan = ctx.getPlan();
        if (plan != null) {
            writer.dump(ctx, "transforms", plan::reachable);
        }
    }
}
