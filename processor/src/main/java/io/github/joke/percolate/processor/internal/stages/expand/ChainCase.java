package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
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
// conversion reads a text only as the first step. A method for the pair excludes each conversion, and a target with two
// text forms is not made from a text through a different type (design D1 and D3 of change
// move-shared-decisions-into-engine).
@RequiredArgsConstructor
class ChainCase {

    private final TypeShapes shapes;
    private final MethodFit fit;
    private final Offers offers;
    private final TextForms textForms;
    private final ResolveCtx ctx;
    private final ExcludedRoutes routes;

    @VisibleForTesting
    List<Structure.Offer> chain(final GoalKey goal, final TypeUse source, final List<Structure.Offer> all) {
        final var target = goal.target();
        final var usable = usable(source, target, all);
        return hasMethodForPair(source, target, all) ? methodsOnly(goal, source, usable) : usable;
    }

    // The conversions and calls that can be a step from the source.
    @VisibleForTesting
    List<Structure.Offer> usable(final TypeUse source, final TypeUse target, final List<Structure.Offer> all) {
        final var isUnreadable = isUnreadableText(source, target);
        return offers.of(all, CONVERT, CALL).stream()
                .filter(offer -> !fit.isGenerated(offer.getRule()))
                .filter(offer -> offer.getRule().getPremises().stream()
                        .noneMatch(premise -> isForbidden(offer.getRule(), premise, source)
                                || (isUnreadable && isDetour(offer.getRule(), premise, source))))
                .collect(toUnmodifiableList());
    }

    // Without the conversions. If one of them had a route from the source, each method for the pair says that it
    // excluded it, for the advice of its error.
    @VisibleForTesting
    List<Structure.Offer> methodsOnly(final GoalKey goal, final TypeUse source, final List<Structure.Offer> usable) {
        final var target = goal.target();
        final var calls = offers.of(usable, CALL);
        final var excluded = offers.of(usable, CONVERT);
        return routes.exist(goal, excluded, rule -> isRouteStep(rule, source, target))
                ? calls.stream()
                        .map(offer ->
                                offer.withExcluding(fit.isForPair(offer.getRule(), source.getType(), target.getType())))
                        .collect(toUnmodifiableList())
                : calls;
    }

    // Whether the rule can lead from the source to the value of an excluded conversion.
    @VisibleForTesting
    boolean isRouteStep(final Rule rule, final TypeUse source, final TypeUse target) {
        return (rule.getKind() == CONVERT || isOtherCall(rule, source, target))
                && rule.getPremises().stream().noneMatch(premise -> isForbidden(rule, premise, source));
    }

    // A call of a method of the author that is not for the pair. A method for the pair is the one that excludes, so it
    // is no step to what it excluded.
    @VisibleForTesting
    boolean isOtherCall(final Rule rule, final TypeUse source, final TypeUse target) {
        return rule.getKind() == CALL
                && !fit.isGenerated(rule)
                && !fit.isForPair(rule, source.getType(), target.getType());
    }

    // Whether the source is a text that percolate cannot read as the target, because two forms are for it.
    @VisibleForTesting
    boolean isUnreadableText(final TypeUse source, final TypeUse target) {
        return shapes.isString(source) && textForms.hasTwo(target.getType(), ctx);
    }

    // A conversion that first needs the text as a value of a different type.
    @VisibleForTesting
    boolean isDetour(final Rule rule, final Premise premise, final TypeUse source) {
        return rule.getKind() == CONVERT
                && premise.getKind() == FROM
                && !premise.getType().equals(source);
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
