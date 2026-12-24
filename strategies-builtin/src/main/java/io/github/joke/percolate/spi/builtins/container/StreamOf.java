package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.Widening;
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static io.github.joke.percolate.spi.Widening.hidesElements;

// Makes a Stream<E> of one value in one step, as handwritten code does: Stream.of(x), or Stream.ofNullable(x) if the
// declared source is nullable. A route through a List or a Set of one element needs two steps, so it never wins.
//
// Only a nullable source can give an empty stream. If a conversion result alone could do that, an element mapping with
// flatMap would leave out elements without an error. Stream.ofNullable weighs slightly more, so Stream.of wins if a
// conversion accepts null. Both weigh more for nullable elements, so a value that is null gives null instead of a
// container with one null element if the target permits both. Stream.ofNullable is the only form for an array, because
// Stream.of(array) makes a stream of its elements.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class StreamOf implements ExpansionStrategy {

    private static final String ELEMENT_ROLE = "element";

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.target().withNullness(NON_NULL);
        if (!ctx.isStream(to.getType())) {
            return Stream.empty();
        }
        final var element = to.argument(0);
        return hidesElements(demand, element, ctx) ? Stream.empty() : ofValue(demand, to, element, ctx);
    }

    @VisibleForTesting
    Stream<Offer> ofValue(final ProduceDemand demand, final TypeUse to, final TypeUse element, final ResolveCtx ctx) {
        final var sourceNullness = valueNullness(demand);
        final var weight = weight(element) + Widening.weight(demand, element, ctx);
        final var ofNullable = singleton("ofNullable", weight + TIE_BREAK, element.withNullness(sourceNullness), to);
        if (ctx.isArray(element.getType())) {
            return Stream.of(Offer.of(ofNullable));
        }
        final var of = singleton("of", weight, element, to);
        return (sourceNullness == NULLABLE ? Stream.of(of, ofNullable) : Stream.of(of)).map(Offer::of);
    }

    @VisibleForTesting
    int weight(final TypeUse element) {
        return element.isNullable() ? CONTAINER + TIE_BREAK : CONTAINER;
    }

    // The value can be null only if the declared source can. An element that is null never becomes an empty stream, see
    // design D7 of change element-nullness: flatMap would leave it out, or a list would change its nesting without an
    // error.
    @VisibleForTesting
    Nullability valueNullness(final ProduceDemand demand) {
        return demand.source()
                .filter(source -> !demand.isElement())
                .map(TypeUse::getNullness)
                .orElse(NON_NULL);
    }

    @VisibleForTesting
    OperationSpec singleton(final String factory, final int weight, final TypeUse element, final TypeUse to) {
        final OperationCodegen codegen = inputs -> CodeBlock.of("$T.$N($L)", Stream.class, factory, inputs.single());
        return OperationSpec.of("Stream." + factory, codegen, weight, List.of(new Port(ELEMENT_ROLE, element)), to);
    }
}
