package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.Premise.Kind.NAMED;
import static io.github.joke.percolate.spi.Premise.Kind.PRESENT;
import static io.github.joke.percolate.spi.Premise.Kind.SOURCE;
import static java.util.stream.Collectors.toUnmodifiableSet;

// The rules of the engine about which offered rule a goal can use.
@RequiredArgsConstructor
class RuleAdmission {

    private final ResolveCtx ctx;
    private final GoalFactory goals;
    private final CallRules callRules;
    private final ResultCheck resultCheck;

    // Why the goal refuses the rule, or empty. A call that would never end has this reason, also if its result does not
    // fit.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        final var unfit = resultCheck.refusalOf(goal, rule);
        if (unfit.isPresent()) {
            return callRules.refusalOf(goal, rule).or(() -> unfit);
        }
        return missingInput(goal, rule).or(() -> callRules.refusalOf(goal, rule));
    }

    @VisibleForTesting
    Optional<Refusal> missingInput(final GoalKey goal, final Rule rule) {
        return rule.getPremises().stream()
                .filter(premise -> premise.getKind() == NAMED)
                .map(premise -> callRules.missingInput(goal, rule, premise))
                .flatMap(Optional::stream)
                .findFirst();
    }

    // Whether the goal can use a rule that nothing refuses. A rule that does not apply is not an error.
    @VisibleForTesting
    boolean applies(final GoalKey goal, final Rule rule) {
        return keepsMembers(goal, rule)
                && !dropsSource(goal, rule)
                && !waitsForContent(goal, rule)
                && rule.getPremises().stream().allMatch(premise -> isPossible(goal, premise));
    }

    // A rule that uses the source of a target with members, or its elements, would silently ignore the members.
    @VisibleForTesting
    boolean keepsMembers(final GoalKey goal, final Rule rule) {
        final var kinds = rule.getPremises().stream().map(Premise::getKind).collect(toUnmodifiableSet());
        return !goal.isStructural() || kinds.contains(PRESENT) || (!kinds.contains(SOURCE) && !kinds.contains(EACH));
    }

    // A conversion passes the declared members on to its premise, for example to the value of an Optional. If the
    // source
    // already has the type of the target, such a conversion would ignore the source completely.
    @VisibleForTesting
    boolean dropsSource(final GoalKey goal, final Rule rule) {
        return !goal.members().isEmpty()
                && goals.passes(goal, goal.target())
                && rule.getPremises().stream().anyMatch(premise -> premise.getKind() == FROM);
    }

    // The members of a target that can be null are read only from a source that is present.
    @VisibleForTesting
    boolean waitsForContent(final GoalKey goal, final Rule rule) {
        return goal.target().isNullable()
                && goal.source().filter(source -> source.canBeAbsent(ctx)).isPresent()
                && rule.getPremises().stream().anyMatch(premise -> premise.getKind() == MEMBER);
    }

    @VisibleForTesting
    boolean isPossible(final GoalKey goal, final Premise premise) {
        switch (premise.getKind()) {
            case SOURCE:
                return goals.passes(goal, premise.getType());
            case FROM:
                return isUsefulStep(goal, premise);
            default:
                return isDeclared(goal, premise);
        }
    }

    // A step from the source to the type of the target would lead back to the same goal.
    @VisibleForTesting
    boolean isUsefulStep(final GoalKey goal, final Premise premise) {
        return goals.isPassed(goal, premise) || !premise.getType().equals(goal.target());
    }

    // A member needs a declaration.
    @VisibleForTesting
    boolean isDeclared(final GoalKey goal, final Premise premise) {
        return premise.getKind() != MEMBER
                || goal.getBinding().member(premise.getName()).isPresent();
    }
}
