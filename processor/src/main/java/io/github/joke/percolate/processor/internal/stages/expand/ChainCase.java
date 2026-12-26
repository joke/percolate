package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static java.util.stream.Collectors.toUnmodifiableList;

// Case 9: two plain values. A generated method is no step of a chain, a step needs no container, and a built-in
// conversion reads a text only as the first step.
@RequiredArgsConstructor
class ChainCase {

    private final TypeShapes shapes;
    private final MethodFit fit;
    private final Offers offers;

    @VisibleForTesting
    List<Structure.Offer> chain(final TypeUse source, final List<Structure.Offer> all) {
        return offers.of(all, CONVERT, CALL).stream()
                .filter(offer -> !fit.isGenerated(offer.getRule()))
                .filter(offer -> offer.getRule().getPremises().stream()
                        .noneMatch(premise -> isForbidden(offer.getRule(), premise, source)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isForbidden(final Rule rule, final Premise premise, final TypeUse source) {
        final var type = premise.getType();
        return premise.getKind() == FROM
                && !type.equals(source)
                && (shapes.isContainer(type) || isLaterText(rule, type, source));
    }

    @VisibleForTesting
    boolean isLaterText(final Rule rule, final TypeUse needed, final TypeUse source) {
        return rule.getKind() == CONVERT && shapes.isString(needed) && !shapes.isString(source);
    }
}
