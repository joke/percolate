package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Premise.Kind.FROM;

// Whether an excluded conversion had a route from the source. The search does not expand an excluded conversion, so
// this asks the extensions for the values that it needs. It creates no goal of the search (design D6 of change
// move-shared-decisions-into-engine).
@RequiredArgsConstructor
class ExcludedRoutes {

    private final Answers answers;
    private final GoalFactory goals;
    private final SearchLimits limits;
    private final ResolveCtx ctx;

    @VisibleForTesting
    boolean exist(final GoalKey goal, final List<Structure.Offer> excluded, final Predicate<Rule> isStep) {
        final var asked = new HashSet<TypeUse>();
        return excluded.stream().anyMatch(offer -> isFed(goal, offer.getRule(), isStep, asked));
    }

    // Whether the source is a value of the rule, or steps lead from the source to one. Each type is asked one time.
    @VisibleForTesting
    boolean isFed(final GoalKey goal, final Rule rule, final Predicate<Rule> isStep, final Set<TypeUse> asked) {
        return isWithinDepth(goal, rule)
                && rule.getPremises().stream()
                        .filter(premise -> premise.getKind() == FROM)
                        .anyMatch(premise -> goals.isPassed(goal, rule, premise)
                                || (asked.add(premise.getType())
                                        && isMade(goals.step(goal, rule, premise.getType()), isStep, asked)));
    }

    @VisibleForTesting
    boolean isMade(final GoalKey needed, final Predicate<Rule> isStep, final Set<TypeUse> asked) {
        return rules(needed).filter(isStep).anyMatch(rule -> isFed(needed, rule, isStep, asked));
    }

    // The limit of the search also ends this one (see SearchLimits).
    @VisibleForTesting
    boolean isWithinDepth(final GoalKey goal, final Rule rule) {
        return rule.getCall().isPresent()
                || limits.tooDeep(goal.getCeiling() + 1, rule).isEmpty();
    }

    // The refusals are of no interest here.
    @VisibleForTesting
    Stream<Rule> rules(final GoalKey goal) {
        final var rules = new ArrayList<Rule>();
        answers.of(goal, ctx).forEach(given -> given.getAnswer().match(rules::add, this::ignore, this::ignore));
        return rules.stream();
    }

    // A refusal or a decline of an offer.
    @VisibleForTesting
    void ignore(final Object refused) {}
}
