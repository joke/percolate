package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Visibility;
import jakarta.inject.Inject;
import java.util.List;
import javax.lang.model.element.VariableElement;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;

// Solves the goals of all generated methods of a mapper: one search, one table (design D3 of change conversion-goals).
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ExpandStage implements Stage {

    private final List<ExpansionStrategy> strategies;
    private final List<Container> containers;
    private final Types types;
    private final Elements elements;
    private final NullabilityResolver resolver;
    private final ProcessorOptions options;
    private final BindingTree bindingTree;
    private final TypeDepth typeDepth;

    @Override
    public void run(final MapperContext ctx) {
        final var directives = ctx.getMethodDirectives();
        if (directives == null) {
            return;
        }
        final var resolveCtx = resolveCtx(ctx);
        final var goals = new GoalFactory(resolveCtx, typeDepth);
        final var search = search(ctx, resolveCtx, goals);
        final var plans = directives.stream()
                .map(method -> planOf(method, search, goals, resolveCtx))
                .collect(toUnmodifiableList());
        ctx.setResolveCtx(resolveCtx);
        ctx.setPlans(plans);
        ctx.setGoals(search.nodes());
    }

    @VisibleForTesting
    ResolveCtx resolveCtx(final MapperContext ctx) {
        return new CompileResolveCtx(
                elements,
                types,
                ctx.getCallableMethods(),
                options.getRaw(),
                new RecordingNullabilityResolver(resolver, ctx),
                containers);
    }

    @VisibleForTesting
    GoalSearch search(final MapperContext ctx, final ResolveCtx resolveCtx, final GoalFactory goals) {
        final var callRules = new CallRules(resolveCtx);
        final var resultCheck = new ResultCheck(resolveCtx);
        final var admission = new RuleAdmission(goals, callRules, resultCheck);
        final var shapes = new TypeShapes(resolveCtx);
        final var fit = new MethodFit(resolveCtx, callRules);
        final var offers = new Offers();
        final var structure = new Structure(
                callRules,
                resultCheck,
                shapes,
                fit,
                offers,
                new DeclaredCase(shapes, offers),
                new ChainCase(shapes, fit, offers));
        return new GoalSearch(
                strategies, resolveCtx, goals, structure, admission, new SearchLimits(typeDepth, ctx::report));
    }

    @VisibleForTesting
    MethodPlan planOf(
            final MethodDirectives directives,
            final GoalSearch search,
            final GoalFactory goals,
            final ResolveCtx resolveCtx) {
        final var method = directives.getMethod();
        final var binding = bindingTree.of(directives);
        final var inputs = inputsOf(directives, resolveCtx);
        final var target = resolveCtx.typeUse(method.getReturnType(), method.getMethod());
        return new MethodPlan(method, binding, inputs, search.search(goals.root(method, target, binding, inputs)));
    }

    @VisibleForTesting
    MethodInputs inputsOf(final MethodDirectives directives, final ResolveCtx resolveCtx) {
        final var parameters = directives.getMethod().getMethod().getParameters();
        return new MethodInputs(range(0, parameters.size())
                .mapToObj(index -> inputOf(directives, parameters.get(index), index, resolveCtx))
                .collect(toUnmodifiableList()));
    }

    @VisibleForTesting
    Input inputOf(
            final MethodDirectives directives,
            final VariableElement parameter,
            final int index,
            final ResolveCtx resolveCtx) {
        final var name = parameter.getSimpleName().toString();
        final var published = directives.getScopeInputOverrides().stream()
                .filter(override -> override.getParameter().equals(parameter))
                .findFirst();
        return new Input(
                name,
                published.map(ScopeInputOverride::getName).orElse(name),
                resolveCtx.typeUse(directives.getMethod().getParameterTypes().get(index), parameter),
                published
                        .filter(override -> override.getVisibility() == Visibility.INHERITED)
                        .isPresent());
    }
}
