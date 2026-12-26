package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;

// Reports why a method has no plan. The nearest goal with a reason wins. A reason that is only a fallback counts only
// if there is no other one. The error is transient, because a later round can add members.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class RealisationDiagnosticsStage implements Stage {

    // The number of mappings of equal names that gives a position.
    private static final Set<Integer> SINGLE = Set.of(1);

    private final UnreachedGoals unreachedGoals;

    // A method with a wrong declaration is not searched, and it has no effect on the other ones. An error of the mapper
    // itself can be the reason why a method has no plan, so it stands alone.
    @Override
    public void run(final MapperContext ctx) {
        if (ctx.isMapperError()) {
            return;
        }
        ctx.getPlans().stream().filter(plan -> !plan.getRoot().isReached()).forEach(plan -> report(ctx, plan));
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final MethodPlan plan) {
        undeclaredSource(plan)
                .ifPresentOrElse(
                        text -> ctx.report(
                                plan.getMethod().getMethod(),
                                error(Subjects.of(plan.getMethod().getMethod(), null, null), text)),
                        () -> explain(ctx, plan));
    }

    // The return value has no source, because the method has not exactly one parameter that can be the implicit one.
    @VisibleForTesting
    Optional<String> undeclaredSource(final MethodPlan plan) {
        final var goal = plan.getRoot().getGoal();
        if (goal.source().isPresent() || isDeclared(plan.getBinding())) {
            return Optional.empty();
        }
        return Optional.of(noSource(plan));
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
        nullResult(plan.getRoot(), root)
                .ifPresentOrElse(
                        found -> report(ctx, plan, placeOf(ctx, plan, found.getValue()), found.getKey()),
                        () -> unreachedGoals
                                .starts(plan.getRoot(), root)
                                .forEach(top ->
                                        explain(ctx, plan, top, unreachedGoals.closest(top.getGoal(), top.getSpot()))));
    }

    // A named method can return null where no null can stand. The reasons of the other goals would name its source.
    @VisibleForTesting
    Optional<Map.Entry<String, Spot>> nullResult(final GoalNode node, final Spot root) {
        return unreachedGoals.below(node, root).entrySet().stream()
                .filter(entry -> isNullResult(entry.getKey().getGoal()))
                .findFirst()
                .map(entry -> Map.entry(nullResultText(entry.getKey().getGoal(), entry.getValue()), entry.getValue()));
    }

    @VisibleForTesting
    boolean isNullResult(final GoalKey goal) {
        return goal.getReturnedBy().isPresent()
                && goal.source().filter(TypeUse::isNullable).isPresent()
                && !goal.target().isNullable();
    }

    @VisibleForTesting
    String nullResultText(final GoalKey goal, final Spot spot) {
        return "using = \"" + goal.getReturnedBy().orElseThrow() + "\": the method can return null, and " + what(spot)
                + " does not accept null here. Name a method whose result is not @Nullable, or let the target accept"
                + " null";
    }

    @VisibleForTesting
    void explain(
            final MapperContext ctx,
            final MethodPlan plan,
            final UnreachedGoals.Miss top,
            final UnreachedGoals.Miss miss) {
        final var reasons = reasons(top.getGoal(), top.getSpot(), miss);
        final var named = named(ctx, top.getGoal(), top.getSpot(), miss.getSpot());
        if (reasons.isEmpty()) {
            final var text = miss.getGoal()
                    .getGoal()
                    .using()
                    .map(name -> misfit(ctx, plan, miss, name))
                    .orElseGet(() -> noConversion(plan, miss) + unusable(ctx, miss) + named);
            report(ctx, plan, placeOf(ctx, plan, miss.getSpot()), text);
        }
        // A fallback says only that a conversion is missing.
        reasons.forEach((text, refusal) -> report(
                ctx,
                plan,
                subjectOf(ctx, plan, miss, refusal),
                naming(refusal.isFallback() ? text + unusable(ctx, miss) : text, named)));
    }

    // The named method of the binding that the missing conversion belongs to, with the types of its parameters and
    // results. It is empty if the binding names none.
    @VisibleForTesting
    String named(final MapperContext ctx, final GoalNode root, final Spot spot, final Spot miss) {
        final var target = miss.isElement() ? miss.getTarget() : miss.getPath();
        return unreachedGoals.below(root, spot).entrySet().stream()
                .filter(entry -> isAbove(entry.getValue(), target))
                .flatMap(entry -> entry.getKey().getGoal().using().stream())
                .findFirst()
                .map(name -> ". @Map names '" + name + "' with using: " + methods(ctx, name))
                .orElse("");
    }

    @VisibleForTesting
    boolean isAbove(final Spot spot, final List<String> target) {
        final var path = spot.getPath();
        return !spot.isElement()
                && path.size() <= target.size()
                && target.subList(0, path.size()).equals(path);
    }

    @VisibleForTesting
    String methods(final MapperContext ctx, final String name) {
        final var resolveCtx = requireNonNull(ctx.getResolveCtx());
        return requireNonNull(ctx.getCallableMethods())
                .named(name)
                .map(MethodCandidate::getMethod)
                .map(method -> "'" + Signatures.of(method) + "' returns "
                        + resolveCtx
                                .typeUse(method.getReturnType(), method.getMethod())
                                .text()
                        + typeParameters(method))
                .sorted()
                .collect(joining(" and "));
    }

    @VisibleForTesting
    String typeParameters(final ResolvedMethod method) {
        return method.getMethod().getTypeParameters().isEmpty()
                ? ""
                : " and has type parameters, which percolate does not fill in";
    }

    // A reason that says what using does is complete.
    @VisibleForTesting
    String naming(final String text, final String named) {
        return text.contains("using = ") ? text : text + named;
    }

    // The place of the refusal, or else the one of the miss.
    @VisibleForTesting
    Subject subjectOf(
            final MapperContext ctx, final MethodPlan plan, final UnreachedGoals.Miss miss, final Refusal refusal) {
        return none().equals(refusal.getSubject()) ? placeOf(ctx, plan, miss.getSpot()) : refusal.getSubject();
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final MethodPlan plan, final Subject subject, final String text) {
        // Each error names the method; a text that names it already is not changed.
        final var named = text.contains(plan.signature()) ? text : plan.signature() + ": " + text;
        ctx.report(plan.getMethod().getMethod(), error(subject, named));
    }

    // The declaration of the target at the spot, else the mapping of equal names that fills its parent if there is one
    // only, else the method.
    @VisibleForTesting
    Subject placeOf(final MapperContext ctx, final MethodPlan plan, final Spot spot) {
        final var element = plan.getMethod().getMethod();
        final var declarations = Optional.ofNullable(ctx.getMethodDirectives()).stream()
                .flatMap(List::stream)
                .filter(directives -> directives.getMethod().getMethod().equals(element))
                .collect(toUnmodifiableList());
        return declarations.stream()
                .flatMap(directives -> directives.getBinds().stream())
                .filter(bind -> bind.getTargetPath().equals(spot.getPath()))
                .map(Bind::getSubject)
                .findFirst()
                .or(() -> filled(declarations, spot.getPath()))
                .orElseGet(() -> Subjects.of(element, null, null));
    }

    @VisibleForTesting
    Optional<Subject> filled(final List<MethodDirectives> declarations, final List<String> path) {
        if (path.isEmpty()) {
            return Optional.empty();
        }
        final var parent = path.subList(0, path.size() - 1);
        final var fills = declarations.stream()
                .flatMap(directives -> directives.getFills().stream())
                .filter(fill -> fill.getTargetPath().equals(parent))
                .collect(toUnmodifiableList());
        return SINGLE.contains(fills.size()) ? Optional.of(fills.get(0).getSubject()) : Optional.empty();
    }

    @VisibleForTesting
    Map<String, Refusal> reasons(final GoalNode root, final Spot spot, final UnreachedGoals.Miss miss) {
        final var unreached = unreachedGoals.below(root, spot);
        return nearest(causes(root, unreached, miss), not(Refusal::isFallback))
                .or(() -> nearest(
                        unreached.entrySet().stream().filter(entry -> isAt(entry.getValue(), miss.getSpot())),
                        Refusal::isFallback))
                .orElseGet(Map::of);
    }

    // A target with declared parts is built from them. If a part is what misses, a reason about the own source of the
    // target is not the cause, and its solutions do not help.
    @VisibleForTesting
    Stream<Map.Entry<GoalNode, Spot>> causes(
            final GoalNode root, final Map<GoalNode, Spot> unreached, final UnreachedGoals.Miss miss) {
        final var isPartMissing =
                root.getGoal().getBinding().isBuilt() && !miss.getGoal().equals(root);
        return unreached.entrySet().stream()
                .filter(entry -> !isPartMissing || !entry.getKey().equals(root));
    }

    // The same place: a reason about a list says nothing about a missing conversion of its elements.
    @VisibleForTesting
    boolean isAt(final Spot spot, final Spot other) {
        return spot.getPath().equals(other.getPath()) && spot.getElements() == other.getElements();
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

    // The conversion that is missing, with the types and the declaration that lead to it.
    @VisibleForTesting
    String noConversion(final MethodPlan plan, final UnreachedGoals.Miss miss) {
        final var goal = miss.getGoal().getGoal();
        final var spot = miss.getSpot();
        final var target = goal.target().text();
        final var from = goal.source().map(source -> " from " + source.text()).orElse("");
        final var parameter =
                goal.source().map(source -> source.text() + " source").orElse("");
        return "no conversion" + from + " to " + target + " for " + what(spot)
                + sourceOf(plan.getBinding(), spot)
                + ". Add a method such as '" + target + " convert(" + parameter + ")'";
    }

    // No method of the name that the author gave connects the source and the target.
    @VisibleForTesting
    String misfit(final MapperContext ctx, final MethodPlan plan, final UnreachedGoals.Miss miss, final String name) {
        final var goal = miss.getGoal().getGoal();
        final var from = goal.source().map(source -> " from " + source.text()).orElse("");
        return "no conversion" + from + " to " + goal.target().text() + " for " + what(miss.getSpot())
                + sourceOf(plan.getBinding(), miss.getSpot()) + " with using = \"" + name + "\": " + methods(ctx, name);
    }

    // The method that would give the missing conversion, if the generated class could call it.
    @VisibleForTesting
    String unusable(final MapperContext ctx, final UnreachedGoals.Miss miss) {
        final var goal = miss.getGoal().getGoal();
        return goal.source()
                .flatMap(source -> ctx.getUnusableMethods().stream()
                        .filter(method -> converts(method, source, goal.target(), requireNonNull(ctx.getResolveCtx())))
                        .findFirst())
                .map(method -> ". The method '" + Signatures.of(method) + "' " + whyUnusable(method)
                        + ", so percolate does not call it")
                .orElse("");
    }

    @VisibleForTesting
    boolean converts(
            final ResolvedMethod method, final TypeUse source, final TypeUse target, final ResolveCtx resolveCtx) {
        final var parameters = method.getParameterTypes();
        return parameters.size() == 1
                && resolveCtx.isAssignable(source.getType(), parameters.get(0))
                && resolveCtx.isAssignable(method.getReturnType(), target.getType());
    }

    @VisibleForTesting
    String whyUnusable(final ResolvedMethod method) {
        return Signatures.whyUnusable(method);
    }

    @VisibleForTesting
    String what(final Spot spot) {
        final var target =
                spot.getTarget().isEmpty() ? "the return value" : "the target '" + join(".", spot.getTarget()) + "'";
        return "an element of ".repeat(spot.getElements()) + target;
    }

    // The source path that the author declared for the target of the spot, if it has one.
    @VisibleForTesting
    String sourceOf(final Binding binding, final Spot spot) {
        if (spot.isElement()) {
            return "";
        }
        var found = Optional.of(binding);
        for (final var name : spot.getPath()) {
            found = found.flatMap(parent -> parent.member(name));
        }
        return found.map(member -> member.getMembers().containsKey(ARGUMENT)
                        ? member.getMembers().get(ARGUMENT)
                        : member)
                .map(Binding::getSourcePath)
                .filter(path -> !path.isEmpty())
                .map(path -> " (source '" + join(".", path) + "')")
                .orElse("");
    }
}
