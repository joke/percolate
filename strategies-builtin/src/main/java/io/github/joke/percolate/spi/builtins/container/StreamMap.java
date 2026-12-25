package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.IncomingValues;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static java.util.stream.Stream.concat;

// The generic, kind-free element transform over a Stream<T> (design D3/D7) — a functor lift: given a demand for
// Stream<B> it offers two scope-owning operations whose input port is the type-variable Stream<A> (a
// PortType#app App over PortType#variable Var 0) and whose child scope is the per-element plan:
//
//   map     (Stream<A> → Stream<B>, child A → B)         — stream.map(a -> …)
//   flatMap (Stream<A> → Stream<B>, child A → Stream<B>) — stream.flatMap(a -> …), which is how a wrapper
//           element (its iterate yields a 0-or-1 stream) is flattened / dropped
//
// It reads no candidate: the element type A is grounded by the engine (design D2) by
// matching the Stream<A> port against an in-scope concrete source — directly when a Stream<X> source exists, or
// via a container's io.github.joke.percolate.spi.SourceProjection when only a List<X>/Optional<X>/… source
// exists (D8). It names no container kind beyond its own Stream; the grounded Stream<A> port is produced
// target-driven by a container's own iterate, so cross-kind composition and flatten emerge from the graph
// rather than from any multi-kind composer.
//
// Both weigh slightly more than the presence map of a single-value container, so a conversion stays inside an Optional
// if both routes are equal; and map wins over flatMap, so nested containers keep their structure.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class StreamMap implements ExpansionStrategy {

    private static final ScopeCodegen MAP =
            (operand, var, body) -> CodeBlock.of("$L$Z.map($N -> $L)", operand, var, body);
    private static final ScopeCodegen FLAT_MAP =
            (operand, var, body) -> CodeBlock.of("$L$Z.flatMap($N -> $L)", operand, var, body);

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (!ctx.isStream(to.getType())) {
            return Stream.empty();
        }
        final var mappings = goal.source().stream()
                .flatMap(ctx::viewsOf)
                .filter(view ->
                        ctx.isStream(view.getType()) && !view.getArguments().isEmpty())
                .map(view -> view.withNullness(NON_NULL))
                .distinct()
                .flatMap(stream -> mappingsOf(stream, to));
        return concat(mappings, nullableElements(to, to.argument(0)));
    }

    @VisibleForTesting
    Stream<Rule> mappingsOf(final TypeUse stream, final TypeUse to) {
        final var element = stream.argument(0);
        return Stream.of(
                mapping("map", CONTAINER + TIE_BREAK, MAP, Premise.from(stream), each(element, to.argument(0))),
                mapping("flatMap", CONTAINER + 2 * TIE_BREAK, FLAT_MAP, Premise.from(stream), each(element, to)));
    }

    // A stream of elements that are never null, used as a stream of nullable elements. For Java both are the same type,
    // and a stream is used only one time, so no code is necessary. It weighs more than the difference
    // between the two forms of StreamOf, because each of them also makes a stream of nullable elements itself.
    @VisibleForTesting
    Stream<Rule> nullableElements(final TypeUse to, final TypeUse element) {
        return element.isNullable()
                ? Stream.of(Rule.of(
                        "nullable elements",
                        2 * TIE_BREAK,
                        IncomingValues::single,
                        Premise.from(nonNull(to.getType(), element.withNullness(NON_NULL)))))
                : Stream.empty();
    }
}
