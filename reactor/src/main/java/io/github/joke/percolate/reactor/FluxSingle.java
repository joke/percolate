package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.reactor.Reactors.FLUX;
import static io.github.joke.percolate.reactor.Reactors.MONO;
import static io.github.joke.percolate.reactor.Reactors.declared;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Weights.CONTAINER;

// Same-paradigm reduction Flux<T> → Mono<T> via flux.single() (design D4): the canonical single-element
// reduction. A developer reducing a stream to one value means exactly one element; next/ last/positional
// selections are distinct intents and are NOT auto-generated (write a manual converter). The result stays
// reactive (a Mono); it never blocks.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class FluxSingle implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (!ctx.isType(to.getType(), MONO)) {
            return Stream.empty();
        }
        return declared(ctx, FLUX, to.argument(0))
                .map(input -> Rule.of(
                        "single",
                        CONTAINER,
                        inputs -> CodeBlock.of("$L$Z.single()", inputs.single()),
                        Premise.from(input)))
                .stream();
    }
}
