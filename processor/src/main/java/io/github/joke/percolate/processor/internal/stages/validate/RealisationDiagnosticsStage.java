package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.lang.String.join;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toMap;

// Reports why a method has no plan. The nearest goal with a reason wins. A reason that is only a fallback counts only
// if
// there is no other one. The error is transient, because a later round can add members.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class RealisationDiagnosticsStage implements Stage {

    private final UnreachedGoals unreachedGoals;

    @Override
    public void run(final MapperContext ctx) {
        if (ctx.hasErrors()) {
            return;
        }
        ctx.getPlans().stream().filter(plan -> !plan.getRoot().isReached()).forEach(plan -> report(ctx, plan));
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final MethodPlan plan) {
        undeclaredSource(plan)
                .ifPresentOrElse(
                        text -> ctx.report(error(Subjects.of(plan.getMethod().getMethod(), null, null), text)),
                        () -> explain(ctx, plan));
    }

    // The return value has no source, because the method has not exactly one parameter that can be the implicit one.
    @VisibleForTesting
    Optional<String> undeclaredSource(final MethodPlan plan) {
        final var goal = plan.getRoot().getGoal();
        final var binding = plan.getBinding();
        if (goal.source().isPresent() || binding.isBound() || binding.isStructural()) {
            return Optional.empty();
        }
        return Optional.of(noSource(plan));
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
        final var miss = unreachedGoals.closest(plan.getRoot(), root);
        final var reasons = reasons(plan.getRoot(), root, miss);
        if (reasons.isEmpty()) {
            ctx.report(error(none(), genericMessage(root, miss)));
        }
        reasons.forEach((text, refusal) -> ctx.report(error(refusal.getSubject(), text)));
    }

    @VisibleForTesting
    Map<String, Refusal> reasons(final GoalNode root, final Spot spot, final UnreachedGoals.Miss miss) {
        final var unreached = unreachedGoals.below(root, spot);
        return nearest(unreached.entrySet().stream(), not(Refusal::isFallback))
                .or(() -> nearest(
                        unreached.entrySet().stream().filter(entry -> entry.getValue()
                                .getPath()
                                .equals(miss.getSpot().getPath())),
                        Refusal::isFallback))
                .orElseGet(Map::of);
    }

    // The texts of the first goal that has one.
    @VisibleForTesting
    Optional<Map<String, Refusal>> nearest(
            final Stream<Map.Entry<GoalNode, Spot>> goals, final Predicate<Refusal> selected) {
        return goals.map(entry -> texts(entry.getKey(), entry.getValue(), selected))
                .filter(texts -> !texts.isEmpty())
                .findFirst();
    }

    @VisibleForTesting
    Map<String, Refusal> texts(final GoalNode goal, final Spot spot, final Predicate<Refusal> selected) {
        return goal.getRefusals().stream()
                .filter(selected)
                .flatMap(refusal -> refusal.getText().apply(spot).stream().map(text -> Map.entry(text, refusal)))
                .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first, LinkedHashMap::new));
    }

    @VisibleForTesting
    String genericMessage(final Spot root, final UnreachedGoals.Miss miss) {
        return "no plan for " + root.label() + ": " + miss.getSpot().label()
                + " has no producer in the graph. Likely missing: a @Map-annotated method whose source produces "
                + miss.getGoal().getGoal().target().getType();
    }
}
