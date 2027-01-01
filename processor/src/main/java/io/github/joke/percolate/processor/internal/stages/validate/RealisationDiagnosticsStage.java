package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.NO_SOURCE;
import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.USING_NULL;
import static java.lang.String.join;
import static java.util.Comparator.comparing;

// Reports why a method has no plan: one error for the method, or one for each branch without a plan. The error is
// transient, because a later round can add members.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class RealisationDiagnosticsStage implements Stage {

    private final UnreachedGoals unreachedGoals;
    private final GapChain chains;
    private final FailureBuilder failures;
    private final FailureRenderer renderer;
    private final SpotSubjects subjects;
    private final ExtensionGuard extensionGuard;

    // A method with a wrong declaration is not searched, and it has no effect on the other ones. An error of the mapper
    // itself can be the reason why a method has no plan, so it stands alone.
    @Override
    public void run(final MapperContext ctx) {
        if (ctx.isMapperError()) {
            return;
        }
        ctx.getPlans().stream()
                .filter(plan -> !plan.getRoot().isReached())
                // The reason of a refusal is code of the extension that refuses.
                .forEach(plan -> extensionGuard.guard(ctx, plan.getMethod(), () -> reported(ctx, plan)));
    }

    // The guard takes work that gives a value.
    @VisibleForTesting
    MethodPlan reported(final MapperContext ctx, final MethodPlan plan) {
        report(ctx, plan);
        return plan;
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final MethodPlan plan) {
        undeclaredSource(plan).ifPresentOrElse(report -> report(ctx, plan, report), () -> explain(ctx, plan));
    }

    // The return value has no source, because the method has not exactly one parameter that can be the implicit one.
    @VisibleForTesting
    Optional<FailureReport> undeclaredSource(final MethodPlan plan) {
        final var goal = plan.getRoot().getGoal();
        if (goal.source().isPresent() || isDeclared(plan.getBinding())) {
            return Optional.empty();
        }
        final var method = Subjects.of(plan.getMethod().getMethod(), null, null);
        return Optional.of(FailureReport.builder()
                .code(NO_SOURCE)
                .method(plan.signature())
                .position(method)
                .declaration(method)
                .headline(noSource(plan))
                .build());
    }

    // Whether the author said where the return value comes from. Branches that have no source explain that themselves.
    @VisibleForTesting
    boolean isDeclared(final Binding binding) {
        return binding.isBound()
                || binding.isStructural()
                || !binding.getBranches().isEmpty();
    }

    @VisibleForTesting
    String noSource(final MethodPlan plan) {
        final var names = plan.getInputs().parameterNames();
        return names.isEmpty()
                ? "the return value of " + plan.signature() + " has no source, because the method has no parameter"
                : "the source of the return value of " + plan.signature()
                        + " is not declared. Name one of its parameters (" + join(", ", names)
                        + "), for example with @Map(source = \"" + names.get(0) + "\")";
    }

    @VisibleForTesting
    void explain(final MapperContext ctx, final MethodPlan plan) {
        final var root = Spot.root(plan.signature());
        nullResult(ctx, plan, root)
                .ifPresentOrElse(report -> report(ctx, plan, report), () -> chains.of(plan.getRoot(), root)
                        .forEach(chain -> report(ctx, plan, failures.build(ctx, plan, chain))));
    }

    // A named method can return null where no null can stand. The reasons of the other goals would name its source.
    @VisibleForTesting
    Optional<FailureReport> nullResult(final MapperContext ctx, final MethodPlan plan, final Spot root) {
        return unreachedGoals.below(plan.getRoot(), root).entrySet().stream()
                .filter(entry -> isNullResult(entry.getKey().getGoal()))
                .min(comparing(entry -> entry.getValue().what()))
                .map(entry -> nullResult(ctx, plan, entry.getKey(), entry.getValue()));
    }

    @VisibleForTesting
    FailureReport nullResult(final MapperContext ctx, final MethodPlan plan, final GoalNode goal, final Spot spot) {
        final var position = subjects.of(ctx, plan, spot);
        return FailureReport.builder()
                .code(USING_NULL)
                .method(plan.signature())
                .position(position)
                .declaration(Subjects.of(plan.getMethod().getMethod(), null, null))
                .declaration(position)
                .headline(nullResultText(goal.getGoal(), spot))
                .correction("Name a method whose result is not @Nullable, or let the target accept null")
                .build();
    }

    @VisibleForTesting
    boolean isNullResult(final GoalKey goal) {
        return goal.getReturnedBy().isPresent()
                && goal.source().filter(TypeUse::isNullable).isPresent()
                && !goal.target().isNullable();
    }

    @VisibleForTesting
    String nullResultText(final GoalKey goal, final Spot spot) {
        return "using = \"" + goal.getReturnedBy().orElseThrow() + "\": the method can return null, and " + spot.what()
                + " does not accept null here";
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final MethodPlan plan, final FailureReport report) {
        ctx.report(plan.getMethod().getMethod(), renderer.render(report, ctx.getMapperType()));
    }
}
