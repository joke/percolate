package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.CompleteTypes;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.UsedType;
import jakarta.inject.Inject;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

import static java.util.stream.Stream.concat;

// Indexes a mapper type's single-parameter, non-Object methods so the engine can later ask which of them
// produce a demanded output type. The genuinely compiler-backed member enumeration lives in the thin
// CallableMethodIndexer; the pure filter (and the assignability-answering IndexCallableMethods view it builds)
// lives in CallableMethodFilter. This stage is thin glue between them.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DiscoverCallableMethodsStage implements Stage {

    private final CallableMethodIndexer indexer;
    private final CallableMethodFilter filter;
    private final CompleteTypes completeTypes;
    private final CalledDeclarations declarations;

    @Override
    public void run(final MapperContext ctx) {
        final var mapperType = ctx.getMapperType();
        // A method of a supertype that does not exist yet would be missing from the mapper without any error.
        concat(Stream.of(mapperType), ctx.getUsedTypes().stream().map(UsedType::getType))
                .filter(type -> !completeTypes.hasAllSupertypes(type))
                .forEach(type -> ctx.report(completeTypes.incomplete(type)));
        final var methods = indexer.index(mapperType, ctx.getUsedTypes());
        declarations.check(ctx, methods);
        ctx.setCallableMethods(filter.filter(ctx, methods));
        ctx.setUnusableMethods(filter.unusable(methods));
        ctx.setMethodNames(filter.names(methods));
    }
}
