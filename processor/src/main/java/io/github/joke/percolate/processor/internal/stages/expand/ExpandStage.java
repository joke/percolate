package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.processor.internal.stages.Specificity;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes;
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePathCheck;
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads;
import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions;
import io.github.joke.percolate.processor.model.MethodTree;
import io.github.joke.percolate.spi.ResolveCtx;
import jakarta.inject.Inject;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// Solves the goals of all generated methods of a mapper: one search, one table (design D3 of change conversion-goals).
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ExpandStage implements Stage {

    private final Answers answers;
    private final Shapes shapes;
    private final SourceReads sourceReads;
    private final TypeDepth typeDepth;
    private final ExtensionGuard extensionGuard;
    private final SourcePathCheck sourcePaths;
    private final ParameterNames parameterNames;
    private final Suggestions suggestions;
    private final TextForms textForms;

    @Override
    public void run(final MapperContext ctx) {
        final var resolveCtx = ctx.getResolveCtx();
        if (resolveCtx == null) {
            return;
        }
        final var goals = new GoalFactory(resolveCtx, typeDepth, new BodyGoals(new TypeShapes(resolveCtx)));
        final var search = search(ctx, resolveCtx, goals);
        final var plans = ctx.getTrees().stream()
                .map(tree -> extensionGuard.guard(ctx, tree.getMethod(), () -> planOf(tree, search, goals, resolveCtx)))
                // After the failure of a strategy the search is incomplete, so no further method uses it.
                .takeWhile(Optional::isPresent)
                .map(Optional::orElseThrow)
                .collect(toUnmodifiableList());
        ctx.setPlans(plans);
        ctx.setGoals(search.nodes());
    }

    @VisibleForTesting
    GoalSearch search(final MapperContext ctx, final ResolveCtx resolveCtx, final GoalFactory goals) {
        final var callRules = new CallRules(resolveCtx, parameterNames);
        final var specificity = new Specificity();
        final var resultCheck = new ResultCheck(resolveCtx);
        final var argumentRefusals = new ArgumentRefusals(callRules, parameterNames, suggestions);
        final var admission = new RuleAdmission(goals, callRules, resultCheck, argumentRefusals);
        final var typeShapes = new TypeShapes(resolveCtx);
        final var fit = new MethodFit(resolveCtx, callRules, specificity);
        final var offers = new Offers();
        final var limits = new SearchLimits(typeDepth, ctx::report);
        final var structure = new Structure(
                callRules,
                resultCheck,
                typeShapes,
                fit,
                offers,
                new DeclaredCase(typeShapes, offers),
                new ChainCase(
                        typeShapes,
                        fit,
                        offers,
                        textForms,
                        resolveCtx,
                        new ExcludedRoutes(answers, goals, limits, resolveCtx)),
                new NamedCase(
                        resolveCtx,
                        callRules,
                        offers,
                        typeShapes,
                        sourcePaths,
                        specificity,
                        new Arguments(argumentRefusals)),
                new BranchCase(typeShapes, offers));
        return new GoalSearch(
                answers,
                shapes,
                sourceReads,
                resolveCtx,
                goals,
                structure,
                admission,
                limits,
                new NamedGoals(goals),
                new Accesses(answers, sourceReads, resolveCtx, goals, limits),
                new NullContradiction(resolveCtx, resultCheck));
    }

    @VisibleForTesting
    MethodPlan planOf(
            final MethodTree tree, final GoalSearch search, final GoalFactory goals, final ResolveCtx resolveCtx) {
        final var method = tree.getMethod();
        final var target = resolveCtx.typeUse(method.getReturnType(), method.getMethod());
        final var root = goals.root(method, target, tree.getBinding(), tree.getInputs());
        return new MethodPlan(method, tree.getBinding(), tree.getInputs(), search.search(root));
    }
}
