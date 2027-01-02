package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.RecordingNullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Describes the result of a method that percolate can call, so that no strategy reads the declaration.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class CallResults {

    private final NullabilityResolver nullness;

    @VisibleForTesting
    TypeUse of(final MapperContext ctx, final ResolvedMethod method) {
        return new RecordingNullabilityResolver(nullness, ctx).resolve(method.getReturnType(), method.getMethod());
    }
}
