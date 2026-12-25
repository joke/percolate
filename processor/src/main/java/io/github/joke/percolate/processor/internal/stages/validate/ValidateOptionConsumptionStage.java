package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanWalk;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.DirectiveInput;
import jakarta.inject.Inject;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;

// Reports each option that has no effect: the author declared it for a target, and no rule of the plan states that it
// used it. A method without a plan is skipped, because its missing plan is the error, and no option can have an effect
// without one. Options of a target without a declaration of its own, for example a table of enum constants alone, are
// not checked, because the strategy that reads them refuses them with a more specific text.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateOptionConsumptionStage implements Stage {

    private final PlanWalk walk;

    @Override
    public void run(final MapperContext ctx) {
        ctx.getPlans().stream().filter(plan -> plan.getRoot().isReached()).forEach(plan -> check(ctx, plan));
    }

    @VisibleForTesting
    void check(final MapperContext ctx, final MethodPlan plan) {
        final var used = used(plan);
        plan.getBinding().optionsByTarget().forEach((path, options) -> report(ctx, path, unused(options, used)));
    }

    @VisibleForTesting
    Set<DirectiveInput> used(final MethodPlan plan) {
        final var used = new HashSet<DirectiveInput>();
        walk.chosen(
                plan,
                (goal, spot) -> used.addAll(
                        Objects.requireNonNull(goal.getWinner()).getRule().getConsumed()));
        return used;
    }

    @VisibleForTesting
    Stream<DirectiveInput> unused(final List<DirectiveInput> options, final Set<DirectiveInput> used) {
        return options.stream().filter(option -> !used.contains(option));
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final String path, final Stream<DirectiveInput> unused) {
        final var target = path.isEmpty() ? "the return value" : "'" + path + "'";
        unused.forEach(option -> ctx.report(error(
                        option.getSubject(),
                        "'" + option.getKey() + "' has no effect on " + target
                                + ": no production in the winning plan consumed it")
                .asPermanent()));
    }
}
