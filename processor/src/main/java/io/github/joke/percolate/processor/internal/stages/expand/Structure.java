package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.TEXT_STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.USE;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.WRAP;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static java.util.stream.Collectors.toUnmodifiableList;

// The types of source and target decide the structure of a mapping (design D1 of change structure-by-type). Of the
// offers of all strategies, a goal keeps those of the first case that applies, and there is no fallback to a later
// case. Cost only selects between the offers that are left. Declared branches for subtypes come before all cases
// (BranchCase), and then a method that the author named (NamedCase). The cases, for a source without declared members:
//
//   1 the same type            use or copy it
//   2 a method for this pair   call it; for a @Nullable target the result can also be non-null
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
    private final NamedCase namedCase;
    private final BranchCase branchCase;

    // The offers that the goal can use. A method that is not used says why, as a fallback.
    @VisibleForTesting
    List<Offer> select(final GoalKey goal, final List<Offer> all, final Consumer<Refusal> refuse) {
        return goal.branches().isEmpty() ? withoutBranches(goal, all, refuse) : branchCase.select(goal, all, refuse);
    }

    @VisibleForTesting
    List<Offer> withoutBranches(final GoalKey goal, final List<Offer> all, final Consumer<Refusal> refuse) {
        return goal.using().isPresent() ? namedCase.select(goal, all, refuse) : byTypes(goal, all, refuse);
    }

    // The types select, because the author named no method.
    @VisibleForTesting
    List<Offer> byTypes(final GoalKey goal, final List<Offer> all, final Consumer<Refusal> refuse) {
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
        endless.filter(refusal -> !isSaidForSequences(goal, rule)).ifPresent(refuse);
        return endless.isPresent();
    }

    // Two sequences have a reason of their own (case 6), and the text of the call would say the same a second time.
    @VisibleForTesting
    boolean isSaidForSequences(final GoalKey goal, final Rule rule) {
        return rule.getCall().filter(callRules::isGenerated).isPresent()
                && goal.source().filter(shapes::isSequence).isPresent()
                && shapes.isSequenceItself(goal.target());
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
        return source.equals(goal.target()) ? same(source, goal.target(), all) : different(goal, source, all, refuse);
    }

    // No method is called for equal types. A value that can be absent and has no use or copy of its own is copied
    // when it is present. So is one with a part whose mark does not agree: its present value is mapped.
    @VisibleForTesting
    List<Offer> same(final TypeUse source, final TypeUse target, final List<Offer> all) {
        final var mapping = shapes.canBeAbsent(source) ? PRESENT : EACH;
        final var same = offers.keeping(all, shapes.hasPartToMap(source, target), mapping);
        return same.isEmpty() ? offers.of(all, PRESENT) : same;
    }

    // Case 2: a method for exactly this pair.
    @VisibleForTesting
    List<Offer> different(
            final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        final var exact = exact(goal, source, offers.of(all, CALL));
        return exact.isEmpty() ? later(goal, source, all, refuse) : exact;
    }

    // A target that can be null is also this pair with a result that is never null. Such a method is second to one
    // with the exact result.
    @VisibleForTesting
    List<Offer> exact(final GoalKey goal, final TypeUse source, final List<Offer> calls) {
        final var exact = fit.exact(source, goal.target(), calls);
        return exact.isEmpty() && takesNonNullResult(goal, source)
                ? fit.exact(source, goal.target().withNullness(NON_NULL), calls)
                : exact;
    }

    // A method for equal types never replaces the use or the copy. An absent value that a default replaces is given to
    // no method with a non-null result, because the default would then have no effect.
    @VisibleForTesting
    boolean takesNonNullResult(final GoalKey goal, final TypeUse source) {
        final var target = goal.target();
        return target.isNullable()
                && !source.equals(target.withNullness(NON_NULL))
                && !(goal.isDefaulted() && shapes.canBeAbsent(source));
    }

    // Cases 3 and 4: an absent source, and a supertype.
    @VisibleForTesting
    List<Offer> later(final GoalKey goal, final TypeUse source, final List<Offer> all, final Consumer<Refusal> refuse) {
        if (shapes.canBeAbsent(source)) {
            return absent(source, goal.target(), all);
        }
        return shapes.isSupertype(source, goal.target())
                ? offers.keeping(all, shapes.hasPartToMap(source, goal.target()), EACH)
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
        return chainCase.chain(goal, source, all);
    }

    // The text names a method that solves it. A step of a chain says nothing: the author did not write its type.
    @VisibleForTesting
    void refuse(final GoalKey goal, final TypeUse source, final String reason, final Consumer<Refusal> refuse) {
        if (goal.getChain() == NO_STEP) {
            final var target = goal.target().text();
            final var text = "no conversion from " + source.text() + " to " + target + ": " + reason;
            refuse.accept(Refusal.at(place -> Optional.of(text))
                    .correcting("Add a method such as '" + target + " convert(" + source.text() + " source)'"));
        }
    }

    // A rule with the strategy that offers it.
    @Value
    @AllArgsConstructor
    static class Offer {
        Class<? extends Extension> strategy;
        Rule rule;

        // Whether the rule is a method for the pair that excluded a conversion. Equality does not use it.
        @With
        @EqualsAndHashCode.Exclude
        boolean excluding;

        Offer(final Class<? extends Extension> strategy, final Rule rule) {
            this(strategy, rule, false);
        }
    }
}
