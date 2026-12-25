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
import static io.github.joke.percolate.reactorblocking.Blockings.isBlockableScalar;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;

// Upward async-to-sync crossing Flux<T> → T via flux.single().block(): the canonical single-element blocking
// reduction, keyed on a plain scalar T and sourcing a Flux<T> through a premise that takes only the source. It is
// partial
// (single() fails unless the Flux has exactly one element), so the element-preserving collectList().block /
// toStream (total) are preferred whenever a List or Stream is wanted — totality dominates, so a multi-element
// target is never silently reduced to one. Weighted strictly above any non-blocking alternative; shipped only
// in the opt-in reactor-blocking module.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class FluxSingleBlock implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (!isBlockableScalar(to.getType(), ctx)) {
            return Stream.empty();
        }
        return declared(ctx, FLUX, to)
                .map(input -> Rule.of(
                                "single().block",
                                Blockings.WEIGHT,
                                inputs -> CodeBlock.of("$L$Z.single()$Z.block()", inputs.single()),
                                Premise.source(input))
                        .withPartial(true))
                .stream();
    }
}
