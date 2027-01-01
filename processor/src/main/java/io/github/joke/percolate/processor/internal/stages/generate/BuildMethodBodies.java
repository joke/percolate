package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanBuilder;
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.SourceVersion;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.type.TypeKind.ARRAY;

// Composes the body of each abstract method from its plan.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class BuildMethodBodies {

    private final ProcessorOptions options;
    private final SourceVersion sourceVersion;
    private final MemberPlanFactory memberPlanFactory;
    private final PlanBuilder planBuilder;
    private final ExtensionGuard extensionGuard;

    @VisibleForTesting
    MethodBodies build(final MapperContext ctx) {
        final var plans = ctx.getPlans();
        final var results = plans.stream().map(planBuilder::build).collect(toUnmodifiableList());
        final var members = memberPlanFactory.forMapper(results, ctx);
        final var bodies = range(0, plans.size())
                .mapToObj(index -> extensionGuard.guard(
                        ctx,
                        plans.get(index).getMethod(),
                        () -> renderMethod(ctx, plans.get(index), results.get(index), members)))
                .flatMap(Optional::stream)
                .collect(toUnmodifiableList());
        return new MethodBodies(bodies, members.fields(), members.methods());
    }

    @VisibleForTesting
    MethodImpl renderMethod(
            final MapperContext ctx, final MethodPlan plan, final Expr result, final MemberPlan members) {
        final var body = new MethodBody(
                new Locals(result, plan.getInputs().parameterNames()),
                members,
                new LocalStyle(options.isLocalsFinal(), options.isLocalsVar()),
                new TypeNameRenderer(),
                requireNonNull(ctx.getResolveCtx()),
                sourceVersion);
        return new MethodImpl(plan.getMethod(), body.render(result), Set.of(), hasGenericArray(result));
    }

    // Java creates no generic array, so a method with a value of such a type has an unchecked cast.
    @VisibleForTesting
    boolean hasGenericArray(final Expr result) {
        return result.values().anyMatch(value -> isGenericArray(value.getType()));
    }

    // Only an array, or a type with type arguments, has arguments.
    @VisibleForTesting
    boolean isGenericArray(final TypeUse use) {
        if (use.getType().getKind() != ARRAY) {
            return false;
        }
        final var component = use.argument(0);
        return component.getType().getKind() == ARRAY
                ? isGenericArray(component)
                : !component.getArguments().isEmpty();
    }
}
