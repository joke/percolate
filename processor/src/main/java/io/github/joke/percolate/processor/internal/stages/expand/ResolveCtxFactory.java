package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.internal.stages.CompleteTypes;
import io.github.joke.percolate.processor.internal.stages.RecordingNullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.container.Container;
import jakarta.inject.Inject;
import java.util.List;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;

import static java.util.Objects.requireNonNull;

// Makes the ResolveCtx of one mapper.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ResolveCtxFactory {

    private final Types types;
    private final Elements elements;
    private final NullabilityResolver resolver;
    private final ProcessorOptions options;
    private final List<Container> containers;
    private final TextForms textForms;
    private final CompleteTypes completeTypes;

    public ResolveCtx of(final MapperContext ctx) {
        return new CompileResolveCtx(
                elements,
                types,
                requireNonNull(ctx.getCallableMethods(), "the methods are discovered before the ResolveCtx is made"),
                options.getRaw(),
                new RecordingNullabilityResolver(resolver, ctx),
                containers,
                textForms,
                elements.getPackageOf(ctx.getMapperType()),
                type -> ctx.report(completeTypes.incomplete(type)));
    }
}
