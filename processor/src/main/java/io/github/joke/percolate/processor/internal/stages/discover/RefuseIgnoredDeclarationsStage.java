package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;

// Refuses mapping declarations on a method of the mapper that has a body. Percolate does not generate such a method, so
// the declarations would have no effect. A name for a parameter is no such declaration: percolate reads it when it
// calls the method.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class RefuseIgnoredDeclarationsStage implements Stage {

    private final CallableMethodIndexer indexer;
    private final CallableMethodFilter filter;
    private final GuardedReaders readers;

    @Override
    public void run(final MapperContext ctx) {
        filter.implemented(indexer.index(ctx.getMapperType(), List.of())).stream()
                .filter(method -> declaresMapping(ctx, method))
                .forEach(method -> refuse(ctx, method));
    }

    @VisibleForTesting
    boolean declaresMapping(final MapperContext ctx, final ResolvedMethod method) {
        return readers.read(ctx, method).declaresMapping();
    }

    // An error of the one method, so that the errors of the other methods are still reported.
    @VisibleForTesting
    void refuse(final MapperContext ctx, final ResolvedMethod method) {
        ctx.report(
                method.getMethod(),
                error(
                                Subjects.of(method.getMethod(), null, null),
                                Signatures.of(method)
                                        + ": the method has a body, so its mapping annotations have no effect. Remove"
                                        + " them, or declare the method without a body")
                        .asPermanent());
    }
}
