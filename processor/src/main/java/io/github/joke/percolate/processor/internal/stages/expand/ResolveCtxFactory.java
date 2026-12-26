package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.ResolveCtx;
import jakarta.inject.Inject;
import java.util.List;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;

// Makes the ResolveCtx of one mapper.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ResolveCtxFactory {

    private final Types types;
    private final Elements elements;
    private final NullabilityResolver resolver;
    private final ProcessorOptions options;
    private final List<Container> containers;

    // Transient: a later round can create the supertype, and then the mapper is complete.
    @VisibleForTesting
    Diagnostic incompleteType(final TypeElement type) {
        return error(
                none(),
                "a supertype of " + type.getQualifiedName()
                        + " does not exist, so percolate cannot see each of its members");
    }

    public ResolveCtx of(final MapperContext ctx) {
        return new CompileResolveCtx(
                elements,
                types,
                ctx.getCallableMethods(),
                options.getRaw(),
                new RecordingNullabilityResolver(resolver, ctx),
                containers,
                type -> ctx.report(incompleteType(type)));
    }
}
