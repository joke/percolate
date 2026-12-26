package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.Rule;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.Premise.Kind.NAMED;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;

// The rules of the engine about which offered rule a goal can use.
@RequiredArgsConstructor
class RuleAdmission {

    private final GoalFactory goals;
    private final CallRules callRules;
    private final ResultCheck resultCheck;

    // Why the goal refuses the rule, or empty.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        return isNamedCall(goal, rule)
                ? missingInput(goal, rule)
                : resultCheck.refusalOf(goal, rule).or(() -> missingInput(goal, rule));
    }

    // The result of a named method is converted to the target, so it does not have to fit.
    @VisibleForTesting
    boolean isNamedCall(final GoalKey goal, final Rule rule) {
        return goal.using().isPresent() && rule.getKind() == CALL;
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
        return rule.getPremises().stream().allMatch(premise -> isPossible(goal, rule, premise));
    }

    @VisibleForTesting
    boolean isPossible(final GoalKey goal, final Rule rule, final Premise premise) {
        switch (premise.getKind()) {
            case SOURCE:
                return goals.accepts(goal, premise.getType());
            case FROM:
                return isUsefulStep(goal, rule, premise);
            default:
                return isDeclared(goal, premise);
        }
    }

    // A step from the source to the type of the target would lead back to the same goal.
    @VisibleForTesting
    boolean isUsefulStep(final GoalKey goal, final Rule rule, final Premise premise) {
        return goals.isPassed(goal, rule, premise) || !premise.getType().equals(goal.target());
    }

    // A member needs a declaration.
    @VisibleForTesting
    boolean isDeclared(final GoalKey goal, final Premise premise) {
        return premise.getKind() != MEMBER
                || goal.getBinding().member(premise.getName()).isPresent();
    }
}
