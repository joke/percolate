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
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;

// Makes a Stream<E> of one value in one step, as handwritten code does: Stream.of(x), or Stream.ofNullable(x) if the
// value can be null. A route through a List, a Set or an Optional of one element needs two steps, so it never wins.
//
// Stream.ofNullable also accepts a non-null value, so it weighs slightly more. It is the only form for an array,
// because Stream.of(array) makes a stream of the elements of the array.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class StreamOf implements ExpansionStrategy {

    private static final String ELEMENT_ROLE = "element";

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.targetType();
        if (!ctx.isStream(to)) {
            return Stream.empty();
        }
        final var element = ctx.typeArgument(to, 0);
        final var ofNullable = singleton("ofNullable", CONTAINER + TIE_BREAK, element, NULLABLE, to);
        if (ctx.isArray(element)) {
            return Stream.of(Offer.of(ofNullable));
        }
        final var of = singleton("of", CONTAINER, element, elementNullness(element, demand), to);
        return Stream.of(of, ofNullable).map(Offer::of);
    }

    // A stream that permits null elements keeps a null value; each other stream must not get one.
    @VisibleForTesting
    Nullability elementNullness(final TypeMirror element, final ProduceDemand demand) {
        return demand.elementNullness(element) == NULLABLE ? NULLABLE : NON_NULL;
    }

    @VisibleForTesting
    OperationSpec singleton(
            final String factory,
            final int weight,
            final TypeMirror element,
            final Nullability elementNullness,
            final TypeMirror to) {
        final OperationCodegen codegen = inputs -> CodeBlock.of("$T.$N($L)", Stream.class, factory, inputs.single());
        return OperationSpec.of(
                "Stream." + factory,
                codegen,
                weight,
                List.of(new Port(ELEMENT_ROLE, element, elementNullness)),
                to,
                NON_NULL);
    }
}
