package io.github.joke.percolate.spi;

import java.util.Optional;

/**
 * The common, myopic decision context handed to an {@link ExpansionStrategy}. It comes in two concrete shapes — a
 * {@link ProduceDemand} (handed to {@link ExpansionStrategy#expand}: "what produces this demanded target?") and a
 * {@link DescendDemand} (handed to {@link ExpansionStrategy#descend}: "what does reading this segment off this parent
 * yield?"). Both expose only what a strategy needs to make a <em>local</em> decision: this super carries the
 * {@code @Map} {@link Directive} in effect (design D9 of change
 * {@code decouple-engine-from-strategy-semantics} — the binding's directive, not a per-segment one), and deliberately
 * exposes neither the graph nor any handle from which a strategy could traverse it, nor any candidate snapshot of
 * in-scope source Values — the engine, not the strategy, sources every input port (design D1). A demand answers no question about nullness: a {@link TypeUse} contains it, and
 * {@link ResolveCtx#typeUse} reads it for a type that a strategy finds.
 */
public interface Demand {

    /** The {@code @Map} configuration in effect for the binding being resolved, if any. */
    Optional<Directive> directive();
}
