package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.processor.internal.stages.Stage;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.warning;
import static java.util.Objects.requireNonNull;

// Reports all warnings of a mapper: those of the check of the names, and those of the rules that the plans use. A rule
// that no plan selected says nothing, and a mapper with an error is not generated, so it has no warnings. A mapper that
// waits for a later round has an error, so it gives each warning one time.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ReportWarningsStage implements Stage {

    private final PlanWalk walk;
    private final SpotSubjects subjects;
    private final ExtensionGuard extensionGuard;

    @Override
    public void run(final MapperContext ctx) {
        if (ctx.hasErrors()) {
            return;
        }
        ctx.getTrees().forEach(tree -> tree.getWarnings().forEach(ctx::report));
        ctx.getPlans().stream()
                .filter(plan -> plan.getRoot().isReached())
                // The text of a warning is code of the extension that gives the rule.
                .forEach(plan -> extensionGuard.guard(ctx, plan.getMethod(), () -> reported(ctx, plan)));
    }

    // The guard takes work that gives a value.
    @VisibleForTesting
    MethodPlan reported(final MapperContext ctx, final MethodPlan plan) {
        report(ctx, plan);
        return plan;
    }

    // Equal texts name the same place, so each is reported one time.
    @VisibleForTesting
    void report(final MapperContext ctx, final MethodPlan plan) {
        warnings(plan).forEach((text, spot) -> ctx.report(warning(subjects.of(ctx, plan, spot), named(plan, text))));
    }

    // The text of each warning of the plan, with the first place that has it.
    @VisibleForTesting
    Map<String, Spot> warnings(final MethodPlan plan) {
        final var found = new LinkedHashMap<String, Spot>();
        walk.chosen(plan, (goal, spot) -> requireNonNull(goal.getWinner())
                .getRule()
                .getWarnings()
                .forEach(text -> found.putIfAbsent(text.apply(spot), spot)));
        return found;
    }

    // Each warning names the method; a text that names it already is not changed.
    @VisibleForTesting
    String named(final MethodPlan plan, final String text) {
        return text.contains(plan.signature()) ? text : plan.signature() + ": " + text;
    }
}
