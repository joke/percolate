package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.AccessPath;
import io.github.joke.percolate.processor.internal.graph.AddValue;
import io.github.joke.percolate.processor.internal.graph.InputDecl;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.MethodScope;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.SourceLocation;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.TargetPath;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.graph.Visibility;
import io.github.joke.percolate.processor.model.GoalSpec;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.ResolvedMethod;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Visibility.LOCAL;
import static io.github.joke.percolate.spi.Visibility.INHERITED;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;

// Mints one method's return-root Value (decomposed out of ExpandStage.Driver.seedReturnRoot by change
// decompose-engine-stages): the only seed of an expansion run, landed through the Applier and marked as the
// method's return root — the authority a method may not satisfy by self-call, and the single root
// extraction/diagnostics/codegen key on. Builds the method's MethodScope with one resolved InputDecl per
// parameter (design D5/D7 of change decouple-engine-from-strategy-semantics) — the one place a method's
// parameters are read and resolved, since MethodScope itself is plain data. A parameter's name/visibility
// default to its own simple name/LOCAL unless a io.github.joke.percolate.spi.DirectiveReader
// published a ScopeInputOverride for it (e.g. @Ambient) — the engine reads no annotation itself.
@RequiredArgsConstructor
final class Seeder {

    private final MapperGraph graph;
    private final Applier applier;
    private final NullabilityResolver resolver;
    private final Map<Scope, GoalSpec> goalSpecs;

    // Mints and marks the return-root Value for method.
    @VisibleForTesting
    Value seed(final ResolvedMethod method) {
        final var scope = new MethodScope(method, declarationsFor(method));
        final var returnType = method.getReturnType();
        final var nullness = resolver.resolve(returnType, method.getMethod());
        final var root =
                applier.apply(graph, new AddValue(scope, new TargetLocation(TargetPath.of("")), returnType, nullness));
        graph.markReturnRoot(root);
        return root;
    }

    // One resolved InputDecl per parameter, named and visibility-marked per any published override.
    @VisibleForTesting
    List<InputDecl> declarationsFor(final ResolvedMethod method) {
        final var overrideByParam = scopeInputOverridesFor(method);
        final var params = method.getMethod().getParameters();
        return range(0, params.size())
                .mapToObj(index -> declarationFor(
                        params.get(index), method.getParameterTypes().get(index), overrideByParam))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    InputDecl declarationFor(
            final VariableElement param,
            final TypeMirror type,
            final Map<VariableElement, ScopeInputOverride> overrideByParam) {
        return new InputDecl(
                new SourceLocation(AccessPath.of(param.getSimpleName().toString())),
                type,
                resolver.resolve(type, param),
                nameOf(param, overrideByParam),
                visibilityOf(param, overrideByParam));
    }

    @VisibleForTesting
    Map<VariableElement, ScopeInputOverride> scopeInputOverridesFor(final ResolvedMethod method) {
        final var goalSpec = goalSpecs.get(new MethodScope(method));
        if (goalSpec == null) {
            return Map.of();
        }
        return goalSpec.getScopeInputOverrides().stream()
                .collect(toMap(ScopeInputOverride::getParameter, identity(), (first, second) -> first));
    }

    @VisibleForTesting
    String nameOf(final VariableElement param, final Map<VariableElement, ScopeInputOverride> overrideByParam) {
        final var override = overrideByParam.get(param);
        return override == null ? param.getSimpleName().toString() : override.getName();
    }

    // Two different Visibility enums are in play — the spi one on the override and the graph one this returns —
    // and both declare INHERITED, so only one of the two can be static-imported.
    @VisibleForTesting
    @SuppressWarnings("PMD.UseStaticImports")
    Visibility visibilityOf(
            final VariableElement param, final Map<VariableElement, ScopeInputOverride> overrideByParam) {
        final var override = overrideByParam.get(param);
        if (override == null) {
            return LOCAL;
        }
        return override.getVisibility() == INHERITED ? Visibility.INHERITED : LOCAL;
    }
}
