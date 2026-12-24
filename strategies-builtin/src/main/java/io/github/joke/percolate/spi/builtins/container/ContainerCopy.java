package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Container.UnarySnippet;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Port.byTypeOrDecline;
import static io.github.joke.percolate.spi.Weights.COPY;
import static io.github.joke.percolate.spi.Widening.isWidened;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.copyCode;

// Copies a source container with the same content as the target, so that a later change of one of them does not change
// the other one. The elements are passed on. The port accepts only a source that is not null, because the copy of null
// throws; the null-safe mapping puts the copy around a source that can be null.
//
// A copy weighs less than a stream with its two steps, and more than a call of a method. A method of the author with
// the same types thus replaces the copy.
//
// The clone of an Integer[] is an Integer[], and it throws if a Double is put into it. An array of a subtype thus gets
// no copy, and the element mapping makes a new Number[].
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ContainerCopy implements ExpansionStrategy {

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.target().withNullness(NON_NULL);
        if (ctx.isArray(to.getType()) && isWidened(demand, to, ctx)) {
            return Stream.empty();
        }
        return copyCode(to.getType(), ctx).map(copy -> offerOf(copy, to)).stream();
    }

    @VisibleForTesting
    Offer offerOf(final UnarySnippet copy, final TypeUse to) {
        final OperationCodegen codegen = inputs -> copy.render(inputs.single());
        return Offer.of(OperationSpec.of("copy", codegen, COPY, List.of(byTypeOrDecline("container", to)), to));
    }
}
