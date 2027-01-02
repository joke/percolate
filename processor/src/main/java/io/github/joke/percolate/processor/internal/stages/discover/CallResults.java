package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.RecordingNullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.Modifiability;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE;
import static io.github.joke.percolate.spi.type.Modifiability.VIEW;
import static java.util.stream.Collectors.toUnmodifiableList;

// Describes the result of a method that percolate can call, so that no strategy reads the declaration. A result is a
// source, so different marks at a part are not the same as no mark: percolate would pass on a part without a mark, and
// one declaration says that this part refuses a change.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class CallResults {

    private final NullabilityResolver nullness;
    private final CallParameters parameters;

    // The declarations are all that the type has of this method, the described one too.
    @VisibleForTesting
    TypeUse of(final MapperContext ctx, final ResolvedMethod method, final List<ResolvedMethod> declarations) {
        final var recording = new RecordingNullabilityResolver(nullness, ctx);
        final var declared = declarations.stream()
                .map(declaration -> resolved(recording, declaration))
                .collect(toUnmodifiableList());
        return agreed(resolved(recording, method), declared);
    }

    @VisibleForTesting
    TypeUse resolved(final NullabilityResolver resolver, final ResolvedMethod declaration) {
        return resolver.resolve(declaration.getReturnType(), declaration.getMethod());
    }

    // Percolate uses the result itself as it is, so different marks there are no mark. With a view, percolate would
    // copy a sorted map on a route that goes on from the result, which it passes on without a mark.
    @VisibleForTesting
    TypeUse agreed(final TypeUse kept, final List<TypeUse> declared) {
        return parameters
                .combined(kept, declared, this::partMark)
                .withModifiability(sharedMark(kept, declared, MODIFIABLE));
    }

    // A part with different marks can refuse a change and can also change, as a view does.
    @VisibleForTesting
    Modifiability partMark(final TypeUse kept, final List<TypeUse> declared) {
        return sharedMark(kept, declared, VIEW);
    }

    @VisibleForTesting
    Modifiability sharedMark(final TypeUse kept, final List<TypeUse> declared, final Modifiability otherwise) {
        final var isShared = declared.stream().allMatch(use -> use.getModifiability() == kept.getModifiability());
        return isShared ? kept.getModifiability() : otherwise;
    }
}
