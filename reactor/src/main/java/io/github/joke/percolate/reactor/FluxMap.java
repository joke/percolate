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

// Maps the elements of a Flux, like StreamMap does for a Stream (design D3/D5). For a goal Flux<B> it takes each view
// of
// the source that is a Flux<A> and gives two rules:
//
//   map     (A to B)       flux.map(a -> ...)
//   flatMap (A to Flux<B>) flux.flatMap(a -> ...)
//
// A Mono is seen as a Flux through the SourceProjection of MonoContainer.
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
