package io.github.joke.percolate.spi;

import java.util.stream.Stream;

/**
 * The second SPI author interface, parallel to {@link ExpansionStrategy} and <b>source-facing</b>. Where an
 * {@code ExpansionStrategy} answers "which rules reach this <em>target</em>?", a {@code SourceProjection} answers
 * "which other types can this <em>source</em> be read as?". A strategy asks this through {@link ResolveCtx#viewsOf}.
 * So a collection source can feed a generic stream mapping: {@code List<X>}, {@code Set<X>}, {@code Optional<X>} and
 * {@code X[]} can be read as {@code Stream<X>}, and the value of that type is made by the {@code iterate} rule of the
 * container.
 *
 * <p>The engine names no kind; all type knowledge is in the implementation. A reactive implementation gives its own
 * intermediate ({@code Flux<X>}), so cross-paradigm bridges are never invented. An implementation MUST give an empty
 * stream for a source that it does not recognise. It is loaded via {@code ServiceLoader} like
 * {@link ExpansionStrategy}; the {@link Container} base implements both interfaces, so a container author still writes
 * a single class.
 */
public interface SourceProjection {

    /**
     * The types that {@code source} can be read as, with the nullness of its element, or {@link Stream#empty()}.
     */
    Stream<TypeUse> project(TypeUse source, ResolveCtx ctx);
}
