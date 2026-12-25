package io.github.joke.percolate.reactorblocking;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.reactorblocking.Blockings.FLUX;
import static io.github.joke.percolate.reactorblocking.Blockings.declared;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;

// Upward async-to-sync crossing Flux<T> → List<T> via flux.collectList().block(): the buffering blocking
// reduction, keyed on a target List<T> and sourcing a Flux<T> through a reuse-only port. Weighted strictly
// above any non-blocking alternative; shipped only in the opt-in reactor-blocking module.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class FluxCollectListBlock implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (!ctx.isList(to.getType())) {
            return Stream.empty();
        }
        return declared(ctx, FLUX, to.argument(0))
                .map(input -> Rule.of(
                        "collectList().block",
                        Blockings.WEIGHT,
                        inputs -> CodeBlock.of("$L$Z.collectList()$Z.block()", inputs.single()),
                        Premise.source(input)))
                .stream();
    }
}
