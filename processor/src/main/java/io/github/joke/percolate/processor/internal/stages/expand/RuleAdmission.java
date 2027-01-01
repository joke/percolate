package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.NAMED;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.OTHERWISE;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CALL;

// The rules of the engine about which offered rule a goal can use.
@RequiredArgsConstructor
class RuleAdmission {

    private final GoalFactory goals;
    private final CallRules callRules;
    private final ResultCheck resultCheck;
    private final ArgumentRefusals argumentRefusals;

    // Why the goal refuses the rule, or empty.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        return isNamedCall(goal, rule)
                ? missingInput(goal, rule)
                : resultCheck
                        .refusalOf(goal, rule)
                        .or(() -> missingInput(goal, rule))
                        .or(() -> undeclared(goal, rule));
    }

    // The refusal of a method that excluded a conversion also names the way to hide the method (design D1 and D6 of
    // change move-shared-decisions-into-engine).
    @VisibleForTesting
    Refusal hinted(final Rule rule, final Refusal refusal) {
        final var hint =
                "put @OnlyByName on '" + rule.getLabel() + "', so that percolate does not select it by its types";
        return refusal.correcting(place -> refusal.getCorrection()
                .apply(place)
                .map(advice -> advice + ". Or " + hint)
                .orElse("Percolate selected it by its types: " + hint));
    }

    // A rule for branches needs a declaration for the values without a branch: a source of the return value, or parts
    // of the target. The strategy does not know whether the author wrote one, so it says why one is necessary.
    @VisibleForTesting
    Optional<Refusal> undeclared(final GoalKey goal, final Rule rule) {
        final var binding = goal.getBinding();
        final var isDeclared =
                binding.isBound() || binding.isBuilt() || goal.using().isPresent();
        return rule.getPremises().stream()
                .filter(premise -> premise.getKind() == OTHERWISE && !isDeclared)
                .map(premise -> Refusal.of(Subjects.none(), premise.getKey()))
                .findFirst();
    }

    // The result of a named method is converted to the target, so it does not have to fit.
    @VisibleForTesting
    boolean isNamedCall(final GoalKey goal, final Rule rule) {
        return goal.using().isPresent() && rule.getKind() == CALL;
    }

    // A parameter by name is asked for only where the goal has them.
    @VisibleForTesting
    Optional<Refusal> missingInput(final GoalKey goal, final Rule rule) {
        return rule.getPremises().stream()
                .filter(premise -> premise.getKind() == NAMED)
                .map(premise -> callRules.missingInput(goal, rule, premise))
                .flatMap(Optional::stream)
                .findFirst()
                .or(() -> goal.hasNamedArguments() ? argumentRefusals.refusalOf(goal, rule) : Optional.empty());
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
            case INPUT:
                return goal.hasNamedArguments();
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
