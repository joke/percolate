package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.stages.Specificity;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// How a method of the mapper or of a used type takes a source and gives a target.
@RequiredArgsConstructor
class MethodFit {

    private final ResolveCtx ctx;
    private final CallRules callRules;
    private final Specificity specificity;

    @VisibleForTesting
    boolean isGenerated(final Rule rule) {
        return rule.getCall().filter(callRules::isGenerated).isPresent();
    }

    // The methods for exactly this pair.
    @VisibleForTesting
    List<Structure.Offer> exact(final TypeUse source, final TypeUse target, final List<Structure.Offer> calls) {
        return calls.stream()
                .filter(offer -> isExact(offer.getRule(), source, target))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isExact(final Rule rule, final TypeUse source, final TypeUse target) {
        return callRules.argument(rule).filter(source::equals).isPresent()
                && rule.getResult().filter(target::equals).isPresent();
    }

    // Whether the method takes a value of source, as Java accepts it, and gives target or its box. A call without a
    // result of its own gives the target.
    @VisibleForTesting
    boolean isForPair(final Rule rule, final TypeMirror source, final TypeMirror target) {
        return callRules
                        .argument(rule)
                        .filter(argument -> ctx.isAssignableType(source, argument.getType()))
                        .isPresent()
                && rule.getResult()
                        .filter(result -> !isSameOrBoxed(result.getType(), target))
                        .isEmpty();
    }

    // Each of the two types accepts the other one: they are the same, or one is the box of the other.
    @VisibleForTesting
    boolean isSameOrBoxed(final TypeMirror a, final TypeMirror b) {
        return ctx.isAssignableType(a, b) && ctx.isAssignableType(b, a);
    }

    // The methods that accept the source and give the target, and of these the most specific ones. A generated method
    // fits only by subtypes.
    @VisibleForTesting
    List<Structure.Offer> fitting(final TypeUse source, final TypeUse target, final List<Structure.Offer> calls) {
        final var fitting = calls.stream()
                .filter(offer -> isFitting(offer.getRule(), source, target))
                .collect(toUnmodifiableList());
        final var subtypes = fitting.stream()
                .filter(offer -> isSubtype(source.getType(), parameter(offer)))
                .collect(toUnmodifiableList());
        final var candidates = subtypes.isEmpty() ? fitting : subtypes;
        return specificity.mostSpecific(candidates, offer -> Map.of("", parameter(offer)), ctx);
    }

    @VisibleForTesting
    boolean isFitting(final Rule rule, final TypeUse source, final TypeUse target) {
        final var isStrict = isGenerated(rule);
        final var argument = callRules.argument(rule);
        final var result = rule.getResult();
        if (argument.isEmpty() || result.isEmpty()) {
            return false;
        }
        return isStrict
                ? fitsAsDeclared(source, argument.get(), result.get(), target)
                : isAccepted(source, argument.get(), result.get(), target);
    }

    @VisibleForTesting
    boolean fitsAsDeclared(final TypeUse source, final TypeUse argument, final TypeUse result, final TypeUse target) {
        return ctx.fits(source, argument) && ctx.fits(result, target);
    }

    @VisibleForTesting
    boolean isAccepted(final TypeUse source, final TypeUse argument, final TypeUse result, final TypeUse target) {
        return ctx.isAssignable(source, argument) && ctx.isAssignable(result, target);
    }

    @VisibleForTesting
    TypeMirror parameter(final Structure.Offer offer) {
        return callRules.argument(offer.getRule()).orElseThrow().getType();
    }

    @VisibleForTesting
    boolean isSubtype(final TypeMirror type, final TypeMirror supertype) {
        return ctx.types().isSubtype(type, supertype);
    }
}
