package io.github.joke.percolate.reactorblocking;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.SourceProjection;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.reactorblocking.Blockings.MONO;
import static io.github.joke.percolate.reactorblocking.Blockings.OPTIONAL;
import static io.github.joke.percolate.reactorblocking.Blockings.declared;
import static io.github.joke.percolate.reactorblocking.Blockings.view;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;

// Upward async-to-sync crossing Mono<T> → Optional<T> via mono.blockOptional(): the presence-preserving
// blocking bridge, keyed on a target Optional<T> and sourcing a Mono<T> through a reuse-only port. Weighted
// strictly above any non-blocking alternative; shipped only in the opt-in reactor-blocking module.
//
// It is also the matching SourceProjection (Mono<X> → Optional<X>): a total grounding view (projected from
// blockOptional, never the partial block/single().block) so an Optional<A> presence-map port grounds its
// element type A against an in-scope reactive Mono<X> source. The view only widens the grounding-match set; the
// concrete Optional<X> is still produced by the weighted reuse-only blockOptional above.
@AutoService({ExpansionStrategy.class, SourceProjection.class})
@NoArgsConstructor
public final class MonoBlockOptional implements ExpansionStrategy, SourceProjection {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (!ctx.isOptional(to.getType())) {
            return Stream.empty();
        }
        return declared(ctx, MONO, to.argument(0))
                .map(input -> Rule.of(
                        "blockOptional",
                        Blockings.WEIGHT,
                        inputs -> CodeBlock.of("$L$Z.blockOptional()", inputs.single()),
                        Premise.source(input)))
                .stream();
    }

    @Override
    public Stream<TypeUse> project(final TypeUse source, final ResolveCtx ctx) {
        return view(source, MONO, OPTIONAL, ctx);
    }
}
