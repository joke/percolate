package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SingleValue;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static java.util.stream.Collectors.toUnmodifiableList;

// What a segment of a source path gives. A path continues after a value that can be absent: an Optional is read as its
// value or null, and the next segment treats that as each other value that can be null.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourceReads {

    private final List<ExpansionStrategy> strategies;

    public Stream<Found> reads(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        final var value = present(parent, ctx);
        final var type = value.map(Present::getType).orElse(parent);
        return strategies.stream().flatMap(strategy -> strategy.reads(type, segment, ctx)
                .map(read -> value.map(present -> after(present, read)).orElse(read))
                .map(read -> new Found(strategy.getClass(), read)));
    }

    // The segments that the parent has, each one time.
    public List<String> properties(final TypeUse parent, final ResolveCtx ctx) {
        final var type = value(parent, ctx);
        return strategies.stream()
                .flatMap(strategy -> strategy.properties(type, ctx))
                .distinct()
                .collect(toUnmodifiableList());
    }

    // The type that the next segment reads: the value of a presence type, else the parent itself.
    @VisibleForTesting
    TypeUse value(final TypeUse parent, final ResolveCtx ctx) {
        return present(parent, ctx).map(Present::getType).orElse(parent);
    }

    public boolean isSequence(final TypeUse type, final ResolveCtx ctx) {
        return ctx.containerOf(type.withNullness(NON_NULL))
                .filter(ContainerView::isSequence)
                .isPresent();
    }

    // The value inside of a presence type that can be read without blocking, and the code that reads it.
    @VisibleForTesting
    Optional<Present> present(final TypeUse parent, final ResolveCtx ctx) {
        return ctx.containerOf(parent.withNullness(NON_NULL))
                .filter(ContainerView::isPresence)
                .filter(view -> ((Presence) view.getContainer())
                        .valueOrNull(CodeBlock.of(""))
                        .isPresent())
                .map(view -> presentOf(parent, view));
    }

    @VisibleForTesting
    Present presentOf(final TypeUse parent, final ContainerView view) {
        final var presence = (Presence) view.getContainer();
        final UnaryOperator<CodeBlock> read =
                container -> presence.valueOrNull(container).orElseThrow();
        return new Present(view.element().withNullness(NULLABLE), read, parent.isNullable());
    }

    @VisibleForTesting
    Read after(final Present present, final Read read) {
        final var codegen = read.getCodegen();
        final OperationCodegen unwrapped =
                inputs -> codegen.render(new SingleValue(value(present, inputs.single()), inputs));
        return new Read(read.getLabel(), read.getWeight(), unwrapped, read.getResult(), read.getSubject());
    }

    // The value of the container, or null if there is no container or no value in it.
    @VisibleForTesting
    CodeBlock value(final Present present, final CodeBlock container) {
        return present.isNullableContainer()
                ? CodeBlock.of(
                        "$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)",
                        Optional.class,
                        container,
                        "present",
                        present.getRead().apply(CodeBlock.of("present")))
                : present.getRead().apply(container);
    }

    // A read with the strategy that gives it.
    @Value
    public static class Found {
        Class<? extends ExpansionStrategy> strategy;
        Read read;
    }

    @Value
    static class Present {
        TypeUse type;
        UnaryOperator<CodeBlock> read;
        boolean nullableContainer;
    }
}
