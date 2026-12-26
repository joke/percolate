package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalKey.Chain;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Rule.Kind;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Rule.Kind.COPY;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.Rule.Kind.USE;
import static io.github.joke.percolate.spi.Rule.Kind.WRAP;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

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

    private final ResolveCtx ctx;
    private final CallRules callRules;
    private final ResultCheck resultCheck;

    // The offers that the goal can use. A method that is not used says why, as a fallback.
    @VisibleForTesting
    List<Offer> select(final GoalKey goal, final List<Offer> offers, final Consumer<Refusal> refuse) {
        final var allowed = offers.stream()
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
        if (goal.getChain() == Chain.TEXT && rule.getKind() == CONVERT) {
            return false;
        }
        final var endless = callRules.refusalOf(goal, rule);
        endless.ifPresent(refuse);
        return endless.isEmpty() && !(goal.getChain() != Chain.NONE && isGenerated(rule));
    }

    @VisibleForTesting
    List<Offer> selected(final GoalKey goal, final List<Offer> offers, final Consumer<Refusal> refuse) {
        if (goal.isStructural()) {
            return declared(goal, offers);
        }
        return goal.source()
                .map(source -> converted(goal, source, offers, refuse))
                .orElseGet(() -> constant(goal, offers));
    }

    // Case 0: the declared members build the target. It can be inside of a container, or absent with the source.
    @VisibleForTesting
    List<Offer> declared(final GoalKey goal, final List<Offer> offers) {
        final var source = goal.source();
        final var isAbsent = source.filter(value -> value.canBeAbsent(ctx)).isPresent();
        if (!goal.members().isEmpty()) {
            final var isWrapped = isContainer(goal.target())
                    && source.filter(this::isSequence).isEmpty();
            if (isAbsent && (isWrapped || goal.target().isNullable())) {
                final var present = of(offers, PRESENT);
                if (!present.isEmpty() || !isWrapped) {
                    return present;
                }
            }
            if (isWrapped) {
                return of(offers, WRAP);
            }
        }
        return of(offers, BUILD);
    }

    // A target without a source: a constant, or a value that is made from nothing.
    @VisibleForTesting
    List<Offer> constant(final GoalKey goal, final List<Offer> offers) {
        final var made = concat(of(offers, CONVERT).stream(), of(offers, CALL).stream());
        final var others = isContainer(goal.target()) ? of(offers, WRAP) : of(offers, BUILD);
        return concat(made, others.stream()).collect(toUnmodifiableList());
    }

    // Cases 1 to 4.
    @VisibleForTesting
    List<Offer> converted(
            final GoalKey goal, final TypeUse source, final List<Offer> offers, final Consumer<Refusal> refuse) {
        final var target = goal.target();
        final var isAbsent = source.canBeAbsent(ctx);
        if (source.equals(target)) {
            final var same = of(offers, USE, COPY);
            if (!same.isEmpty() || !isAbsent) {
                return same;
            }
        }
        final var exact = of(offers, CALL).stream()
                .filter(offer -> isExact(offer.getRule(), source, target))
                .collect(toUnmodifiableList());
        if (!exact.isEmpty()) {
            return exact;
        }
        if (isAbsent) {
            final var passed = passedOn(source, target, offers);
            return passed.isEmpty() ? of(offers, PRESENT) : passed;
        }
        return isSupertype(source, target) ? of(offers, USE, COPY) : structured(goal, source, offers, refuse);
    }

    // A null that stays null needs no mapping: Java accepts such a value in a supertype that can also be null.
    @VisibleForTesting
    List<Offer> passedOn(final TypeUse source, final TypeUse target, final List<Offer> offers) {
        return source.isNullable() && target.isNullable() && isSupertype(source, target) ? of(offers, USE) : List.of();
    }

    // Cases 5 to 8.
    @VisibleForTesting
    List<Offer> structured(
            final GoalKey goal, final TypeUse source, final List<Offer> offers, final Consumer<Refusal> refuse) {
        final var target = goal.target();
        final var fitting = fitting(source, target, of(offers, CALL));
        if (!fitting.isEmpty()) {
            return fitting;
        }
        final var each = of(offers, EACH);
        final var isSequence = isSequence(source);
        if (!each.isEmpty() || (isSequence && isSequenceItself(target))) {
            if (each.isEmpty()) {
                // A strategy that knows why says so itself.
                refuse(
                        goal,
                        source,
                        "percolate cannot map these sequences element by element",
                        refusal -> refuse.accept(refusal.asFallback(true)));
            }
            return each;
        }
        if (isContainer(target)) {
            return of(offers, WRAP);
        }
        if (isSequence) {
            refuse(goal, source, "a sequence never becomes one value", refuse);
            return List.of();
        }
        return chain(source, offers);
    }

    // Case 9. A generated method is no step of a chain, a step needs no container, and a built-in conversion reads a
    // text only as the first step.
    @VisibleForTesting
    List<Offer> chain(final TypeUse source, final List<Offer> offers) {
        return of(offers, CONVERT, CALL).stream()
                .filter(offer -> !isGenerated(offer.getRule()))
                .filter(offer -> offer.getRule().getPremises().stream()
                        .noneMatch(premise -> isForbidden(offer.getRule(), premise, source)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isGenerated(final Rule rule) {
        return rule.getCall().filter(callRules::isGenerated).isPresent();
    }

    @VisibleForTesting
    boolean isForbidden(final Rule rule, final Premise premise, final TypeUse source) {
        final var type = premise.getType();
        if (premise.getKind() != Premise.Kind.FROM || type.equals(source)) {
            return false;
        }
        return isContainer(type) || (rule.getKind() == CONVERT && isString(type) && !isString(source));
    }

    // The text names a method that solves it. A step of a chain says nothing: the author did not write its type.
    @VisibleForTesting
    void refuse(final GoalKey goal, final TypeUse source, final String reason, final Consumer<Refusal> refuse) {
        if (goal.getChain() == Chain.NONE) {
            final var target = goal.target().text();
            final var text = "no conversion from " + source.text() + " to " + target + ": " + reason
                    + ". Add a method such as '" + target + " convert(" + source.text() + " source)'";
            refuse.accept(Refusal.at(place -> Optional.of(text)));
        }
    }

    @VisibleForTesting
    List<Offer> of(final List<Offer> offers, final Kind... kinds) {
        final var wanted = List.of(kinds);
        return offers.stream()
                .filter(offer -> wanted.contains(offer.getRule().getKind()))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isExact(final Rule rule, final TypeUse source, final TypeUse target) {
        return callRules.argument(rule).filter(source::equals).isPresent()
                && rule.getResult().filter(target::equals).isPresent();
    }

    // A primitive value also feeds each supertype of its wrapper type. An array of a different component is mapped
    // element by element.
    @VisibleForTesting
    boolean isSupertype(final TypeUse source, final TypeUse target) {
        final var from = source.getType();
        final var to = target.getType();
        if (ctx.isArray(from) && ctx.isArray(to) && !ctx.isSameType(from, to)) {
            return false;
        }
        if (!ctx.isPrimitive(from) || ctx.isPrimitive(to)) {
            return ctx.fits(source, target);
        }
        final var boxed = ctx.boxed(from);
        return !ctx.isSameType(boxed, to) && ctx.fits(TypeUse.nonNull(boxed), target);
    }

    // The methods that accept the source and give the target, and of these the most specific ones. A generated method
    // fits only by subtypes.
    @VisibleForTesting
    List<Offer> fitting(final TypeUse source, final TypeUse target, final List<Offer> calls) {
        final var fitting = calls.stream()
                .filter(offer -> isFitting(offer.getRule(), source, target))
                .collect(toUnmodifiableList());
        final var subtypes = fitting.stream()
                .filter(offer -> isSubtype(source.getType(), parameter(offer)))
                .collect(toUnmodifiableList());
        final var candidates = subtypes.isEmpty() ? fitting : subtypes;
        return candidates.stream()
                .filter(offer ->
                        candidates.stream().noneMatch(other -> isMoreSpecific(parameter(other), parameter(offer))))
                .collect(toUnmodifiableList());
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
                ? ctx.fits(source, argument.get()) && ctx.fits(result.get(), target)
                : ctx.isAssignable(source, argument.get()) && ctx.isAssignable(result.get(), target);
    }

    @VisibleForTesting
    TypeMirror parameter(final Offer offer) {
        return callRules.argument(offer.getRule()).orElseThrow().getType();
    }

    @VisibleForTesting
    boolean isMoreSpecific(final TypeMirror parameter, final TypeMirror than) {
        return !ctx.isSameType(parameter, than) && isSubtype(parameter, than);
    }

    @VisibleForTesting
    boolean isSubtype(final TypeMirror type, final TypeMirror supertype) {
        return ctx.types().isSubtype(type, supertype);
    }

    // A source can be a subtype of a sequence. A target is the container itself.
    @VisibleForTesting
    boolean isSequence(final TypeUse source) {
        return ctx.viewOf(source).filter(ContainerView::isSequence).isPresent();
    }

    @VisibleForTesting
    boolean isSequenceItself(final TypeUse target) {
        return ctx.containerOf(target.withNullness(NON_NULL))
                .filter(ContainerView::isSequence)
                .isPresent();
    }

    @VisibleForTesting
    boolean isContainer(final TypeUse type) {
        return ctx.containerOf(type.withNullness(NON_NULL)).isPresent();
    }

    @VisibleForTesting
    boolean isString(final TypeUse type) {
        return ctx.isType(type.getType(), "java.lang.String");
    }

    // A rule with the strategy that offers it.
    @Value
    static class Offer {
        Class<? extends ExpansionStrategy> strategy;
        Rule rule;
    }
}
