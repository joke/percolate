package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.ScopeCodegen;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;

// The generic, kind-free element transform over a Flux<T> — the reactive twin of StreamMap, keyed to
// reactor.core.publisher.Flux instead of java.util.stream.Stream (design D3/D5). Given a demand for Flux<B> it
// offers two scope-owning operations whose input port is the type-variable Flux<A> and whose child scope is the
// per-element plan:
//
//   map     (Flux<A> → Flux<B>, child A → B)       — flux.map(a -> …)
//   flatMap (Flux<A> → Flux<B>, child A → Flux<B>) — flux.flatMap(a -> …)
//
// It reads no candidate: A is grounded by the engine by matching the
// Flux<A> port against an in-scope source — directly when a Flux<X> source exists, or via MonoContainer's
// SourceProjection when only a Mono<X> source exists. The engine cannot tell flux.map from stream.map.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class FluxMap implements ExpansionStrategy {

    private static final String FLUX = "reactor.core.publisher.Flux";
    private static final ScopeCodegen MAP =
            (operand, var, body) -> CodeBlock.of("$L$Z.map($N -> $L)", operand, var, body);
    private static final ScopeCodegen FLAT_MAP =
            (operand, var, body) -> CodeBlock.of("$L$Z.flatMap($N -> $L)", operand, var, body);

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (!ctx.isType(to.getType(), FLUX)) {
            return Stream.empty();
        }
        return goal.source().stream()
                .flatMap(ctx::viewsOf)
                .filter(view ->
                        ctx.isType(view.getType(), FLUX) && !view.getArguments().isEmpty())
                .map(view -> view.withNullness(NON_NULL))
                .distinct()
                .flatMap(flux -> Stream.of(
                        Rule.mapping(
                                "map",
                                CONTAINER + TIE_BREAK,
                                MAP,
                                Premise.from(flux),
                                Premise.each(flux.argument(0), to.argument(0).withNullness(NON_NULL))),
                        Rule.mapping(
                                "flatMap",
                                CONTAINER + 2 * TIE_BREAK,
                                FLAT_MAP,
                                Premise.from(flux),
                                Premise.each(flux.argument(0), to))));
    }
}
