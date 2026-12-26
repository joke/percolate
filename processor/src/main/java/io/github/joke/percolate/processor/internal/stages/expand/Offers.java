package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Rule.Kind;
import java.util.List;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// Picks the offers of some kinds.
class Offers {

    @VisibleForTesting
    List<Structure.Offer> of(final List<Structure.Offer> offers, final Kind... kinds) {
        final var wanted = List.of(kinds);
        return offers.stream()
                .filter(offer -> wanted.contains(offer.getRule().getKind()))
                .collect(toUnmodifiableList());
    }
}
