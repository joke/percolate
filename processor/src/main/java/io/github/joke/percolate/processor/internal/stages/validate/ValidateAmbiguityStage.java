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
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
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
        if (isNamedCall(goal)) {
            checkNamed(goal, spot, messages);
            return;
        }
        final var cheapest = settler.cheapest(goal);
        if (cheapest.size() > ONE_ROUTE) {
            messages.accept(
                    "ambiguous conversion to " + goal.getGoal().target().getType() + " for " + spot.description()
                            + ": " + join(" and ", routes(cheapest))
                            + " have the same cost. Remove one of them, " + naming(cheapest, spot)
                            + "or add a method that does the whole conversion in one step");
        }
    }

    @VisibleForTesting
    boolean isNamedCall(final GoalNode goal) {
        return goal.getGoal().using().isPresent()
                && requireNonNull(goal.getWinner()).getRule().getKind() == CALL;
    }

    // Cost does not select between the methods of one name, so each one with a plan is a route.
    @VisibleForTesting
    void checkNamed(final GoalNode goal, final Spot spot, final Consumer<String> messages) {
        final var calls = settler.reached(goal);
        if (calls.size() > ONE_ROUTE) {
            messages.accept("ambiguous method for " + spot.description() + ": using = \""
                    + goal.getGoal().using().orElseThrow() + "\" names " + join(" and ", routes(calls))
                    + ", and both can take the source. Give the methods different names");
        }
    }

    // A method can be named for a declared target only, not for an element. A name helps only if it tells the routes
    // apart.
    @VisibleForTesting
    String naming(final List<RuleNode> routes, final Spot spot) {
        return tellsApart(routes) && !spot.isElement() ? "name one of the methods with using in @Map, " : "";
    }

    @VisibleForTesting
    boolean tellsApart(final List<RuleNode> routes) {
        final var names = routes.stream()
                .flatMap(rule -> rule.getRule().getCall().stream())
                .map(call -> call.getMethod().getMethod().getSimpleName().toString())
                .collect(toUnmodifiableList());
        return !names.isEmpty() && names.stream().distinct().count() == names.size();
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
