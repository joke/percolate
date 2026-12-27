package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Rule.Kind;
import java.util.List;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.COPY;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Rule.Kind.USE;
import static java.util.stream.Collectors.toUnmodifiableList;

// Picks the offers of some kinds.
class Offers {

    // Cases 1 and 4 use or copy the value. Parts whose marks for modifiability do not agree are mapped instead, if a
    // strategy maps them (design D3 of change add-unmodifiable-collections).
    @VisibleForTesting
    List<Structure.Offer> keeping(final List<Structure.Offer> offers, final boolean hasPartToMap) {
        final var mapped = hasPartToMap ? of(offers, EACH) : List.<Structure.Offer>of();
        return mapped.isEmpty() ? of(offers, COPY, USE) : mapped;
    }

    @VisibleForTesting
    List<Structure.Offer> of(final List<Structure.Offer> offers, final Kind... kinds) {
        final var wanted = List.of(kinds);
        return offers.stream()
                .filter(offer -> wanted.contains(offer.getRule().getKind()))
                .collect(toUnmodifiableList());
    }
}
