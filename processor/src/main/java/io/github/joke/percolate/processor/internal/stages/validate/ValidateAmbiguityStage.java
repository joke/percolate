package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.CostSettler;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.method.MethodCandidate;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.AMBIGUOUS;
import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.AMBIGUOUS_USING;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CALL;
import static java.lang.String.join;
import static java.util.Comparator.comparing;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// Reports each goal of a plan that two rules reach with the same cost. percolate never chooses between them.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateAmbiguityStage implements Stage {

    private static final int ONE_ROUTE = 1;

    private final CostSettler settler;
    private final PlanWalk walk;
    private final SpotSubjects subjects;
    private final FailureRenderer renderer;

    @Override
    public void run(final MapperContext ctx) {
        if (ctx.isMapperError()) {
            return;
        }
        final var failures = new LinkedHashMap<String, FailureReport>();
        ctx.getPlans().stream()
                .filter(plan -> plan.getRoot().isReached())
                .forEach(plan -> collect(ctx, plan, failures));
        failures.values().forEach(report -> ctx.report(renderer.render(report, ctx.getMapperType())));
    }

    // One report for each different headline. Equal methods of a mapper give the same one.
    @VisibleForTesting
    void collect(final MapperContext ctx, final MethodPlan plan, final Map<String, FailureReport> failures) {
        walk.chosen(plan, (goal, spot) -> check(goal, spot)
                .ifPresent(found -> failures.putIfAbsent(found.getHeadline(), report(ctx, plan, spot, found))));
    }

    @VisibleForTesting
    Optional<Ambiguity> check(final GoalNode goal, final Spot spot) {
        if (isNamedCall(goal)) {
            return checkNamed(goal, spot);
        }
        final var cheapest = settler.cheapest(goal);
        if (cheapest.size() <= ONE_ROUTE) {
            return Optional.empty();
        }
        return Optional.of(new Ambiguity(
                AMBIGUOUS,
                "ambiguous conversion to " + goal.getGoal().target().getType() + " for " + spot.description() + ": "
                        + join(" and ", routes(cheapest)) + " have the same cost",
                "Remove one of them, " + naming(cheapest, spot)
                        + "or add a method that does the whole conversion in one step",
                cheapest));
    }

    @VisibleForTesting
    boolean isNamedCall(final GoalNode goal) {
        return goal.getGoal().using().isPresent()
                && requireNonNull(goal.getWinner()).getRule().getKind() == CALL;
    }

    // Cost does not select between the methods of one name, so each one with a plan is a route.
    @VisibleForTesting
    Optional<Ambiguity> checkNamed(final GoalNode goal, final Spot spot) {
        final var calls = settler.reached(goal);
        if (calls.size() <= ONE_ROUTE) {
            return Optional.empty();
        }
        return Optional.of(new Ambiguity(
                AMBIGUOUS_USING,
                "ambiguous method for " + spot.description() + ": using = \""
                        + goal.getGoal().using().orElseThrow() + "\" names " + join(" and ", routes(calls))
                        + ", and both can take the source",
                "Give the methods different names",
                calls));
    }

    // Each equal route is shown, at the declaration of the method.
    @VisibleForTesting
    FailureReport report(final MapperContext ctx, final MethodPlan plan, final Spot spot, final Ambiguity found) {
        final var method = Subjects.of(plan.getMethod().getMethod(), null, null);
        return FailureReport.builder()
                .code(found.getCode())
                .method(plan.signature())
                .headline(found.getHeadline())
                .position(method)
                .declaration(method)
                .declaration(subjects.of(ctx, plan, spot))
                .routes(found.getRules().stream()
                        .map(this::route)
                        .sorted(comparing(FailureReport.Route::getName))
                        .collect(toUnmodifiableList()))
                .correction(found.getCorrection())
                .build();
    }

    @VisibleForTesting
    FailureReport.Route route(final RuleNode rule) {
        final var called = rule.getRule()
                .getCall()
                .map(call -> Subjects.of(call.getMethod().getMethod(), null, null));
        return new FailureReport.Route(
                name(rule),
                "offered by " + rule.getStrategy().getName(),
                Optional.empty(),
                called.stream().collect(toUnmodifiableList()));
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

    // What one goal is ambiguous about.
    @Value
    static class Ambiguity {
        FailureCode code;
        String headline;
        String correction;
        List<RuleNode> rules;
    }
}
