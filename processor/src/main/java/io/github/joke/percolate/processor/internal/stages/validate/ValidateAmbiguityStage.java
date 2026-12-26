package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.CostSettler;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;

// Reports each goal of a plan that two rules reach with the same cost. percolate never chooses between them.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateAmbiguityStage implements Stage {

    private static final int ONE_ROUTE = 1;

    private final CostSettler settler;
    private final PlanWalk walk;

    @Override
    public void run(final MapperContext ctx) {
        if (ctx.isMapperError()) {
            return;
        }
        final var messages = new LinkedHashMap<String, Subject>();
        ctx.getPlans().stream().filter(plan -> plan.getRoot().isReached()).forEach(plan -> collect(plan, messages));
        messages.forEach((message, subject) -> ctx.report(error(subject, message)));
    }

    @VisibleForTesting
    void collect(final MethodPlan plan, final Map<String, Subject> messages) {
        final var method = Subjects.of(plan.getMethod().getMethod(), null, null);
        walk.chosen(plan, (goal, spot) -> check(goal, spot, message -> messages.putIfAbsent(message, method)));
    }

    @VisibleForTesting
    void check(final GoalNode goal, final Spot spot, final Consumer<String> messages) {
        final var cheapest = settler.cheapest(goal);
        if (cheapest.size() > ONE_ROUTE) {
            messages.accept(
                    "ambiguous conversion to " + goal.getGoal().target().getType() + " for " + spot.description()
                            + ": " + join(" and ", routes(cheapest))
                            + " have the same cost. Remove one of them, or add a method that does the whole conversion in one"
                            + " step");
        }
    }

    // The names of the routes. Two strategies can give equal names, which then also state the strategy.
    @VisibleForTesting
    List<String> routes(final List<RuleNode> rules) {
        final var distinct = rules.stream().map(this::name).distinct().count() == rules.size();
        return rules.stream()
                .map(rule -> distinct
                        ? name(rule)
                        : name(rule) + " of " + rule.getStrategy().getName())
                .sorted()
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    String name(final RuleNode rule) {
        return "'" + rule.getRule().getCall().map(this::methodName).orElseGet(rule.getRule()::getLabel) + "'";
    }

    @VisibleForTesting
    String methodName(final MethodCandidate call) {
        final var method = call.getMethod().getMethod();
        return method.getEnclosingElement() + "." + method;
    }
}
