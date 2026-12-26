package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.TEXT_STEP;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Rule.Kind.COPY;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.Rule.Kind.USE;
import static io.github.joke.percolate.spi.Rule.Kind.WRAP;
import static java.util.stream.Collectors.toUnmodifiableList;

// The types of source and target decide the structure of a mapping (design D1 of change structure-by-type). Of the
// offers of all strategies, a goal keeps those of the first case that applies, and there is no fallback to a later
// case. Cost only selects between the offers that are left. The cases, for a source without declared members:
//
//   1 the same type            use or copy it
//   2 a method for this pair   call it
//   3 the source can be absent map the present value
//   4 a supertype              use or copy it
//   5 a method fits as in Java call the most specific one
//   6 two sequences            map each element
//   7 a target container       wrap the converted value
//   8 a source sequence        refused
//   9 two plain values         the cheapest chain of conversions
@RequiredArgsConstructor
class Structure {

    private final CallRules callRules;
    private final ResultCheck resultCheck;
    private final TypeShapes shapes;
    private final MethodFit fit;
    private final Offers offers;
    private final DeclaredCase declaredCase;
    private final ChainCase chainCase;

    // The offers that the goal can use. A method that is not used says why, as a fallback.
    @VisibleForTesting
    List<Offer> select(final GoalKey goal, final List<Offer> all, final Consumer<Refusal> refuse) {
        final var allowed = all.stream()
                .filter(offer -> isAllowed(goal, offer.getRule(), refuse))
                .collect(toUnmodifiableList());
        final var selected = selected(goal, allowed, refuse);
        allowed.stream()
                .filter(offer -> offer.getRule().getKind() == CALL && !selected.contains(offer))
                .forEach(offer -> resultCheck
                        .refusalOf(goal, offer.getRule())
                        .ifPresent(refusal -> refuse.accept(refusal.asFallback(true))));
        return selected;
    }

    // A method is no candidate for its own complete source, and a chain calls no generated method.
    @VisibleForTesting
    boolean isAllowed(final GoalKey goal, final Rule rule, final Consumer<Refusal> refuse) {
        return !isSecondReading(goal, rule) && !isEndless(goal, rule, refuse) && !isGeneratedStep(goal, rule);
    }

    // A text that a method reads was already converted once.
    @VisibleForTesting
    boolean isSecondReading(final GoalKey goal, final Rule rule) {
        return goal.getChain() == TEXT_STEP && rule.getKind() == CONVERT;
    }

    @VisibleForTesting
    boolean isEndless(final GoalKey goal, final Rule rule, final Consumer<Refusal> refuse) {
        final var endless = callRules.refusalOf(goal, rule);
        endless.ifPresent(refuse);
        return endless.isPresent();
    }

    @VisibleForTesting
    boolean isGeneratedStep(final GoalKey goal, final Rule rule) {
        return goal.getChain() != NO_STEP && fit.isGenerated(rule);
    }

    @VisibleForTesting
    List<Offer> selected(final GoalKey goal, final List<Offer> all, final Consumer<Refusal> refuse) {
        if (goal.isStructural()) {
            return declaredCase.declared(goal, all);
        }
        return goal.source()
                .map(source -> converted(goal, source, all, refuse))
                .orElseGet(() -> declaredCase.constant(goal, all));
    }

    // Case 1: the same type.
    @VisibleForTesting
    List<Offer> converted(
            final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        return same(source, goal.target(), all).orElseGet(() -> different(goal, source, all, refuse));
    }

    // A value of the same type that can be absent can also need its own method.
    @VisibleForTesting
    Optional<List<Offer>> same(final TypeUse source, final TypeUse target, final List<Offer> all) {
        if (!source.equals(target)) {
            return Optional.empty();
        }
        final var same = offers.of(all, USE, COPY);
        return Optional.of(same).filter(found -> !found.isEmpty() || !shapes.canBeAbsent(source));
    }

    // Case 2: a method for exactly this pair.
    @VisibleForTesting
    List<Offer> different(
            final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        final var exact = fit.exact(source, goal.target(), offers.of(all, CALL));
        return exact.isEmpty() ? later(goal, source, all, refuse) : exact;
    }

    // Cases 3 and 4: an absent source, and a supertype.
    @VisibleForTesting
    List<Offer> later(final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        if (shapes.canBeAbsent(source)) {
            return absent(source, goal.target(), all);
        }
        return shapes.isSupertype(source, goal.target())
                ? offers.of(all, USE, COPY)
                : structured(goal, source, all, refuse);
    }

    @VisibleForTesting
    List<Offer> absent(final TypeUse source, final TypeUse target, final List<Offer> all) {
        final var passed = passedOn(source, target, all);
        return passed.isEmpty() ? offers.of(all, PRESENT) : passed;
    }

    // A null that stays null needs no mapping: Java accepts such a value in a supertype that can also be null.
    @VisibleForTesting
    List<Offer> passedOn(final TypeUse source, final TypeUse target, final List<Offer> all) {
        return source.isNullable() && target.isNullable() && shapes.isSupertype(source, target)
                ? offers.of(all, USE)
                : List.of();
    }

    // Case 5: a method that fits.
    @VisibleForTesting
    List<Offer> structured(
            final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        final var fitting = fit.fitting(source, goal.target(), offers.of(all, CALL));
        return fitting.isEmpty()
                ? elements(goal, source, all, refuse).orElseGet(() -> single(goal, source, all, refuse))
                : fitting;
    }

    // Case 6: two sequences.
    @VisibleForTesting
    Optional<List<Offer>> elements(
            final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        final var each = offers.of(all, EACH);
        if (!each.isEmpty()) {
            return Optional.of(each);
        }
        if (!shapes.isSequence(source) || !shapes.isSequenceItself(goal.target())) {
            return Optional.empty();
        }
        // A strategy that knows why says so itself.
        refuse(
                goal,
                source,
                "percolate cannot map these sequences element by element",
                refusal -> refuse.accept(refusal.asFallback(true)));
        return Optional.of(each);
    }

    // Cases 7 to 9: a target container, a source sequence, and two plain values.
    @VisibleForTesting
    List<Offer> single(
            final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        if (shapes.isContainer(goal.target())) {
            return offers.of(all, WRAP);
        }
        if (shapes.isSequence(source)) {
            refuse(goal, source, "a sequence never becomes one value", refuse);
            return List.of();
        }
        return chainCase.chain(source, all);
    }

    // The text names a method that solves it. A step of a chain says nothing: the author did not write its type.
    @VisibleForTesting
    void refuse(final GoalKey goal, final TypeUse source, final String reason, final Consumer<Refusal> refuse) {
        if (goal.getChain() == NO_STEP) {
            final var target = goal.target().text();
            final var text = "no conversion from " + source.text() + " to " + target + ": " + reason
                    + ". Add a method such as '" + target + " convert(" + source.text() + " source)'";
            refuse.accept(Refusal.at(place -> Optional.of(text)));
        }
    }

    // A rule with the strategy that offers it.
    @Value
    static class Offer {
        Class<? extends ExpansionStrategy> strategy;
        Rule rule;
    }
}
