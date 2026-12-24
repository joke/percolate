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
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;

// Makes a Stream<E> of one value in one step, as handwritten code does: Stream.of(x), or Stream.ofNullable(x) if the
// declared source is nullable. A route through a List or a Set of one element needs two steps, so it never wins.
//
// Only a nullable source can give an empty stream. If a conversion result alone could do that, an element mapping with
// flatMap would leave out elements without an error. Stream.ofNullable weighs slightly more, so Stream.of wins if a
// conversion accepts null. It is the only form for an array, because Stream.of(array) makes a stream of its elements.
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
        final var sourceNullness = valueNullness(demand);
        final var ofNullable = singleton("ofNullable", CONTAINER + TIE_BREAK, element.withNullness(sourceNullness), to);
        if (ctx.isArray(element.getType())) {
            return Stream.of(Offer.of(ofNullable));
        }
        final var of = singleton("of", CONTAINER, element, to);
        return (sourceNullness == NULLABLE ? Stream.of(of, ofNullable) : Stream.of(of)).map(Offer::of);
    }

    // The value can be null only if the declared source can.
    @VisibleForTesting
    Nullability valueNullness(final ProduceDemand demand) {
        return demand.source().map(TypeUse::getNullness).orElse(NON_NULL);
    }

    @VisibleForTesting
    OperationSpec singleton(final String factory, final int weight, final TypeUse element, final TypeUse to) {
        final OperationCodegen codegen = inputs -> CodeBlock.of("$T.$N($L)", Stream.class, factory, inputs.single());
        return OperationSpec.of("Stream." + factory, codegen, weight, List.of(new Port(ELEMENT_ROLE, element)), to);
    }
}
