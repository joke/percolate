package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Rule.Kind;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static java.util.stream.Collectors.toUnmodifiableList;

// Case 9: two plain values. A generated method is no step of a chain, a step needs no container, and a built-in
// conversion reads a text only as the first step. A method for the pair excludes each conversion (design D1 of change
// move-shared-decisions-into-engine).
@RequiredArgsConstructor
class ChainCase {

    private final TypeShapes shapes;
    private final MethodFit fit;
    private final Offers offers;

    @VisibleForTesting
    List<Structure.Offer> chain(final TypeUse source, final TypeUse target, final List<Structure.Offer> all) {
        final var kinds = hasMethodForPair(source, target, all) ? new Kind[] {CALL} : new Kind[] {CONVERT, CALL};
        return offers.of(all, kinds).stream()
                .filter(offer -> !fit.isGenerated(offer.getRule()))
                .filter(offer -> offer.getRule().getPremises().stream()
                        .noneMatch(premise -> isForbidden(offer.getRule(), premise, source)))
                .collect(toUnmodifiableList());
    }

    // Whether the author has a method that takes the source and gives the target. The nullness is not compared: a
    // method that does not fit because of it is an error of the mapper, which no conversion must hide.
    @VisibleForTesting
    boolean hasMethodForPair(final TypeUse source, final TypeUse target, final List<Structure.Offer> all) {
        return offers.of(all, CALL).stream()
                .map(Structure.Offer::getRule)
                .anyMatch(rule -> !fit.isGenerated(rule) && fit.isForPair(rule, source.getType(), target.getType()));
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
