package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Weights;
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.reactor.Reactors.MONO;
import static io.github.joke.percolate.reactor.Reactors.declared;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;

// Same-paradigm reduction Mono<T> → Mono<Optional<T>> via mono.singleOptional() (design D4): a target-driven
// conversion keyed on a concrete Mono<Optional<T>>, sourcing a concrete Mono<T> port. It surfaces emptiness as
// an Optional while staying reactive; it never blocks.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class SingleOptional implements ExpansionStrategy {

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.target().withNullness(NON_NULL);
        if (!ctx.isType(to.getType(), MONO)) {
            return Stream.empty();
        }
        final var inner = to.argument(0);
        if (!ctx.isOptional(inner.getType())) {
            return Stream.empty();
        }
        return declared(ctx, MONO, inner.argument(0))
                .map(mono -> OperationSpec.of(
                        "singleOptional",
                        (OperationCodegen) inputs -> CodeBlock.of("$L$Z.singleOptional()", inputs.single()),
                        Weights.STEP,
                        List.of(new Port("mono", mono)),
                        to))
                .map(Offer::of)
                .stream();
    }
}
