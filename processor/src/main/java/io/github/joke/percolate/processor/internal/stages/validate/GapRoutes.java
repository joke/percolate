package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.Operand;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.conversion.Premise;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Premise.Kind.BRANCH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.INPUT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.OTHERWISE;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.PRESENT;
import static java.util.Comparator.comparing;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;

// The routes of a goal without a plan: which ones an author can act on, and which single one leads further. The result
// does not depend on the order of the rules.
@NoArgsConstructor(onConstructor_ = @Inject)
public class GapRoutes {

    private static final int ONE = 1;

    // The premises whose value is a place of its own in the source or in the target.
    private static final Set<Premise.Kind> PLACES = Set.of(MEMBER, EACH, PRESENT, BRANCH, OTHERWISE, INPUT);

    // The rules that an author can act on, sorted by their strategy and label.
    @VisibleForTesting
    List<RuleNode> shown(final GoalNode goal) {
        return goal.getRules().stream()
                .filter(rule -> isShown(goal, rule))
                .sorted(comparing((RuleNode rule) -> rule.getStrategy().getName())
                        .thenComparing(rule -> rule.getRule().getLabel())
                        .thenComparing(this::called))
                .collect(toUnmodifiableList());
    }

    // The method that the rule calls, which tells two methods of one name apart.
    @VisibleForTesting
    String called(final RuleNode rule) {
        return rule.getRule()
                .getCall()
                .map(call -> Signatures.of(call.getMethod()))
                .orElse("");
    }

    // The shown rules that need the same one place as via, so that a step of the chain names each of them.
    @VisibleForTesting
    List<RuleNode> alike(final GoalNode goal, final RuleNode via) {
        final var needed = unreached(via);
        if (needed.size() != ONE) {
            return List.of(via);
        }
        return shown(goal).stream()
                .filter(rule -> unreached(rule).size() == ONE
                        && unreached(rule).get(0).getGoal().equals(needed.get(0).getGoal()))
                .collect(toUnmodifiableList());
    }

    // A method of the author, a step with a value that the source already gives, or a step into parts of the types.
    @VisibleForTesting
    boolean isShown(final GoalNode goal, final RuleNode rule) {
        return rule.getRule().getCall().isPresent()
                || rule.getOperands().stream().anyMatch(this::isGiven)
                || unreached(rule).stream().allMatch(operand -> isPlace(goal, operand));
    }

    @VisibleForTesting
    boolean isGiven(final Operand operand) {
        return operand.getGoal().map(GoalNode::isReached).orElse(true);
    }

    @VisibleForTesting
    List<Operand> unreached(final RuleNode rule) {
        return rule.getOperands().stream().filter(not(this::isGiven)).collect(toUnmodifiableList());
    }

    // An intermediate value of a conversion is no place, because the author did not write its type.
    @VisibleForTesting
    boolean isPlace(final GoalNode goal, final Operand operand) {
        return !goal.getGoal().getPath().isEmpty()
                || PLACES.contains(operand.getPremise().getKind())
                || operand.getGoal()
                        .filter(needed -> needed.getGoal().getBinding().isBuilt())
                        .isPresent();
    }

    // The rule that alone leads to one further place, or empty if the routes divide here.
    @VisibleForTesting
    Optional<RuleNode> leading(final GoalNode goal) {
        final var candidates = shown(goal).stream()
                .filter(rule -> unreached(rule).size() == ONE
                        && isPlace(goal, unreached(rule).get(0)))
                .collect(toUnmodifiableList());
        final var targets = candidates.stream()
                .map(rule -> unreached(rule).get(0).getGoal().orElseThrow())
                .distinct()
                .count();
        return targets == ONE ? Optional.of(candidates.get(0)) : Optional.empty();
    }

    // The rules and declines that are only counted.
    @VisibleForTesting
    int hidden(final GoalNode goal) {
        final var rules = goal.getRules().size() - shown(goal).size();
        final var declines = goal.getDeclines().stream()
                .filter(decline -> decline.getCorrection().isEmpty())
                .count();
        return rules + (int) declines;
    }
}
