package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.expand.NamedCalls;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.method.MethodCandidate;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.type.TypeUse.nonNull;
import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;

// The words for a gap: the conversion that is missing, and the methods that stand near it.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class GapText {

    private final UnreachedGoals unreachedGoals;
    private final NamedCalls calls;

    // The conversion that is missing, with the types and the declaration that lead to it.
    @VisibleForTesting
    String noConversion(final MethodPlan plan, final GapChain.Link miss) {
        return "no conversion" + types(miss) + " for " + miss.getSpot().what()
                + sourceOf(plan.getBinding(), miss.getSpot());
    }

    // No method of the name that the author gave connects the source and the target.
    @VisibleForTesting
    String misfit(final MapperContext ctx, final MethodPlan plan, final GapChain.Link miss, final String name) {
        return noConversion(plan, miss) + " with using = \"" + name + "\": " + methods(ctx, name);
    }

    @VisibleForTesting
    String types(final GapChain.Link miss) {
        final var goal = miss.getGoal().getGoal();
        final var from = goal.source().map(source -> " from " + source.text()).orElse("");
        return from + " to " + goal.target().text();
    }

    // The method that would give the gap, as a correction.
    @VisibleForTesting
    String addMethod(final GapChain.Link miss) {
        final var goal = miss.getGoal().getGoal();
        final var parameter =
                goal.source().map(source -> source.text() + " source").orElse("");
        return "Add a method such as '" + goal.target().text() + " convert(" + parameter + ")'";
    }

    // The named method of the binding that the missing conversion belongs to, with the types of its parameters and
    // results. It is empty if the binding names none.
    @VisibleForTesting
    String named(final MapperContext ctx, final GapChain.Link top, final Spot miss) {
        final var target = miss.isElement() ? miss.getTarget() : miss.getPath();
        return unreachedGoals.below(top.getGoal(), top.getSpot()).entrySet().stream()
                .filter(entry -> isAbove(entry.getValue(), target))
                .flatMap(entry -> entry.getKey().getGoal().using().stream())
                .sorted()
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

    // The method that would give the missing conversion, if the generated class could call it.
    @VisibleForTesting
    String unusable(final MapperContext ctx, final GoalNode miss) {
        final var goal = miss.getGoal();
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
                && resolveCtx.isAssignableType(source, nonNull(parameters.get(0)))
                && resolveCtx.isAssignableType(nonNull(method.getReturnType()), target);
    }

    @VisibleForTesting
    String whyUnusable(final ResolvedMethod method) {
        return Signatures.whyUnusable(method);
    }

    // A method that takes no source can take the parameters of the mapper method by their names. The options for the
    // source have to go with it.
    @VisibleForTesting
    Optional<String> withoutSource(final MapperContext ctx, final MethodPlan plan, final GoalNode miss) {
        final var goal = miss.getGoal();
        return goal.using()
                .filter(name -> hasSource(goal))
                .filter(name -> takesOnlyByName(ctx, plan, goal, name))
                .map(name -> "Remove source" + options(goal) + " from @Map, so that '" + name
                        + "' gets the parameters of the mapper method by their names");
    }

    // With a default, the source stands below the target.
    @VisibleForTesting
    boolean hasSource(final GoalKey goal) {
        return goal.source().isPresent() || goal.getBinding().member(ARGUMENT).isPresent();
    }

    @VisibleForTesting
    boolean takesOnlyByName(final MapperContext ctx, final MethodPlan plan, final GoalKey goal, final String name) {
        final var resolveCtx = requireNonNull(ctx.getResolveCtx());
        return !calls.takesSource(name, goal.target(), plan.getInputs(), resolveCtx)
                && calls.takesByName(name, goal.target(), plan.getInputs(), plan.getMethod(), resolveCtx);
    }

    @VisibleForTesting
    String options(final GoalKey goal) {
        final var binding = goal.getBinding();
        return binding.getOptions().isEmpty() && binding.member(ARGUMENT).isEmpty()
                ? ""
                : " and the options that need it";
    }

    // A reason of a strategy calls what has to take a value the target. For an argument, this is the parameter.
    @VisibleForTesting
    String targetOfArgument(final Spot spot) {
        return spot.getArgument().isEmpty()
                ? ""
                : ". Here, \"the target\" means the parameter '" + spot.getArgument()
                        + "' of the method that using names";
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
