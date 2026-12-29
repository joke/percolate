package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.TypeUse.nullable;
import static java.util.stream.Collectors.toUnmodifiableList;

// What a segment of a source path gives. A path continues after a value that can be absent: an Optional is read as its
// value or null, and the next segment treats that as each other value that can be null. It only states the types; the
// code for an absent value comes from the search.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourceReads {

    private final List<Accessor> accessors;

    // The reads of a present value. After a value that can be absent, the result can be absent, too.
    public Stream<Found> reads(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        final var value = value(parent, ctx);
        final var present = value.withNullness(NON_NULL);
        return accessors.stream().flatMap(accessor -> accessor.accessors(present, segment, ctx)
                .map(read -> value.isNullable() ? absentable(read, ctx) : read)
                .map(read -> new Found(accessor.getClass(), read)));
    }

    // The segments that the parent has, each one time.
    public List<String> properties(final TypeUse parent, final ResolveCtx ctx) {
        final var type = value(parent, ctx);
        return accessors.stream()
                .flatMap(accessor -> accessor.segments(type, ctx))
                .distinct()
                .collect(toUnmodifiableList());
    }

    // The type that the next segment reads: the value of a presence type, which can be null, else the parent itself.
    public TypeUse value(final TypeUse parent, final ResolveCtx ctx) {
        return presence(parent, ctx)
                .map(view -> view.element().withNullness(NULLABLE))
                .orElse(parent);
    }

    // The code that reads the value of a presence type or null, or empty for each other parent.
    public Optional<OperationCodegen> unwrap(final TypeUse parent, final ResolveCtx ctx) {
        return presence(parent, ctx).map(view -> unwrapping((Presence) view.getContainer()));
    }

    public boolean isSequence(final TypeUse type, final ResolveCtx ctx) {
        return ctx.containerOf(type.withNullness(NON_NULL))
                .filter(ContainerView::isSequence)
                .isPresent();
    }

    // The view of a presence type whose value can be read without blocking.
    @VisibleForTesting
    Optional<ContainerView> presence(final TypeUse parent, final ResolveCtx ctx) {
        return ctx.containerOf(parent.withNullness(NON_NULL))
                .filter(ContainerView::isPresence)
                .filter(view -> ((Presence) view.getContainer())
                        .valueOrNull(CodeBlock.of(""))
                        .isPresent());
    }

    @VisibleForTesting
    OperationCodegen unwrapping(final Presence presence) {
        return inputs -> presence.valueOrNull(inputs.single()).orElseThrow();
    }

    // A read after a value that can be absent: its value can be null, and a primitive one has its wrapper type.
    @VisibleForTesting
    Read absentable(final Read read, final ResolveCtx ctx) {
        final var result = read.getResult();
        final var type = result.getType();
        final var absentable = ctx.kind(type).isPrimitive() ? nullable(ctx.boxed(type)) : result.withNullness(NULLABLE);
        return new Read(read.getLabel(), read.getWeight(), read.getCodegen(), absentable, read.getSubject());
    }

    // A read with the class of the accessor that gives it.
    @Value
    public static class Found {
        Class<? extends Extension> strategy;
        Read read;
    }
}
