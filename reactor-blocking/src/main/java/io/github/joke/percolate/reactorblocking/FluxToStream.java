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

import static io.github.joke.percolate.reactorblocking.Blockings.FLUX;
import static io.github.joke.percolate.reactorblocking.Blockings.STREAM;
import static io.github.joke.percolate.reactorblocking.Blockings.declared;
import static io.github.joke.percolate.reactorblocking.Blockings.view;

// Upward async-to-sync crossing Flux<T> → Stream<T> via flux.toStream(): a distinct (lazily streaming, not
// buffering) blocking bridge into the JDK Stream world — not redundant with collectList().block() + iterate
// (that fully buffers first). Keyed on a target Stream<T> and sourcing a Flux<T> through a premise that takes only the
// source.
// Weighted strictly above any non-blocking alternative; shipped only in the opt-in reactor-blocking module.
//
// It is also the matching SourceProjection (Flux<X> → Stream<X>): a total view, so an element mapping of a JDK
// stream can use a reactive Flux<X> source. That lets Flux<DTO> → List<DAO> with an element conversion generate. The
// view only adds a type that the source can be read as; the Stream<X> itself is still made by the weighted toStream
// rule above, which takes only the source.
@AutoService({ExpansionStrategy.class, SourceProjection.class})
@NoArgsConstructor
public final class FluxToStream implements ExpansionStrategy, SourceProjection {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target();
        if (!ctx.isStream(to.getType())) {
            return Stream.empty();
        }
        return declared(ctx, FLUX, to.argument(0))
                .map(input -> Rule.of(
                        "toStream",
                        Blockings.WEIGHT,
                        inputs -> CodeBlock.of("$L$Z.toStream()", inputs.single()),
                        Premise.source(input)))
                .stream();
    }

    @Override
    public Stream<TypeUse> project(final TypeUse source, final ResolveCtx ctx) {
        return view(source, FLUX, STREAM, ctx);
    }
}
