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
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SourceProjection;
import io.github.joke.percolate.spi.Visibility;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.lang.model.element.VariableElement;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;

// Solves the goals of all generated methods of a mapper: one search, one table (design D3 of change conversion-goals).
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ExpandStage implements Stage {

    private final List<ExpansionStrategy> strategies;
    private final List<SourceProjection> projections;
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
                .collect(Collectors.toUnmodifiableList());
        ctx.setResolveCtx(resolveCtx);
        ctx.setPlans(plans);
        ctx.setGoals(search.nodes());
    }

    ResolveCtx resolveCtx(final MapperContext ctx) {
        return new CompileResolveCtx(
                elements,
                types,
                ctx.getCallableMethods(),
                options.getRaw(),
                new RecordingNullabilityResolver(resolver, ctx),
                projections);
    }

    GoalSearch search(final MapperContext ctx, final ResolveCtx resolveCtx, final GoalFactory goals) {
        final var admission =
                new RuleAdmission(resolveCtx, goals, new CallRules(resolveCtx), new ResultCheck(resolveCtx));
        return new GoalSearch(strategies, resolveCtx, goals, admission, new SearchLimits(typeDepth, ctx::report));
    }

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

    MethodInputs inputsOf(final MethodDirectives directives, final ResolveCtx resolveCtx) {
        final var parameters = directives.getMethod().getMethod().getParameters();
        return new MethodInputs(IntStream.range(0, parameters.size())
                .mapToObj(index -> inputOf(directives, parameters.get(index), index, resolveCtx))
                .collect(Collectors.toUnmodifiableList()));
    }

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
