package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.internal.stages.expand.BindingTree;
import io.github.joke.percolate.processor.internal.stages.expand.ResolveCtxFactory;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.MethodTree;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.Visibility;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.lang.model.element.VariableElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.Diagnostic.warning;
import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// Resolves all names of each method before the search: each source path, each target path and each ignored property. A
// wrong name never reaches the search, all of them are reported in one compilation, and a method with such an error is
// not searched. The errors are transient, because a later round can add members.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ResolveNamesStage implements Stage {

    private final ResolveCtxFactory resolveCtxFactory;
    private final BindingTree bindingTree;
    private final SourcePathCheck sourcePaths;
    private final TargetCheck targets;
    private final ExtensionGuard extensionGuard;
    private final NamedMethodCheck namedMethods;
    private final SourceCheck sourceCheck;
    private final ParameterNames parameterNames;

    @Override
    public void run(final MapperContext ctx) {
        final var directives = ctx.getMethodDirectives();
        if (directives == null) {
            return;
        }
        final var resolveCtx = resolveCtxFactory.of(ctx);
        ctx.setResolveCtx(resolveCtx);
        ctx.setTrees(directives.stream()
                .flatMap(method -> extensionGuard
                        .guard(ctx, method.getMethod(), () -> resolve(ctx, method, resolveCtx))
                        .flatMap(Function.identity())
                        .stream())
                .collect(toUnmodifiableList()));
    }

    // The tree of the method, or empty if a declaration of it is wrong.
    @VisibleForTesting
    Optional<MethodTree> resolve(
            final MapperContext ctx, final MethodDirectives directives, final ResolveCtx resolveCtx) {
        final var method = directives.getMethod();
        final var element = method.getMethod();
        final var inputs = inputsOf(directives, resolveCtx);
        final var targetErrors = new ArrayList<NameError>();
        final var scope = new TargetCheck.Scope(
                resolveCtx,
                subjectsOf(directives),
                Subjects.of(element, null, null),
                targetErrors,
                ctx.isBroken(element),
                inputs,
                directives.getLevels().getTarget(),
                new ArrayList<>());
        final var target = resolveCtx.typeUse(method.getReturnType(), element);
        final var binding = targets.check(scope, bindingTree.of(directives), target, List.of());
        final var errors = new ArrayList<NameError>();
        directives.getBinds().stream()
                .filter(bind -> !scope.isInSequence(bind.getTargetPath()))
                .forEach(bind -> sourcePaths.check(bind, inputs, resolveCtx).ifPresent(errors::add));
        directives.getFills().stream()
                .filter(fill -> fill.getTargetPath().contains(ARGUMENT))
                .forEach(fill -> errors.add(noProperty(fill)));
        directives.getMethods().values().forEach(named -> namedMethods
                .check(named, ctx)
                .ifPresent(errors::add));
        // After a wrong declaration, also an unset property of the target, a path is missing: the source is not
        // checked.
        sourceCheck.check(scope, directives, binding, isFaulty(scope, errors));
        errors.addAll(targetErrors);
        once(errors, inputs.unnamed())
                .forEach(found -> ctx.report(element, error(found.getSubject(), named(method, found))));
        return ctx.isBroken(element)
                ? Optional.empty()
                : Optional.of(new MethodTree(method, binding, inputs, warnings(method, scope.getWarnings())));
    }

    // Unknown parameter names of the method are one error, not one for each declaration that needs a name.
    @VisibleForTesting
    List<NameError> once(final List<NameError> errors, final Optional<String> unnamed) {
        final Predicate<NameError> isUnnamed =
                error -> unnamed.filter(error.getMessage()::contains).isPresent();
        return concat(
                        errors.stream().filter(isUnnamed.negate()),
                        errors.stream().filter(isUnnamed).limit(1))
                .collect(toUnmodifiableList());
    }

    // Whether a declaration of the method is wrong or rejected, or a property of its target is unset.
    @VisibleForTesting
    boolean isFaulty(final TargetCheck.Scope scope, final List<NameError> wrongSources) {
        return scope.isRejected()
                || !wrongSources.isEmpty()
                || !scope.getErrors().isEmpty();
    }

    @VisibleForTesting
    List<Diagnostic> warnings(final ResolvedMethod method, final List<NameError> found) {
        return found.stream()
                .map(warning -> warning(warning.getSubject(), named(method, warning)))
                .collect(toUnmodifiableList());
    }

    // Each text names its method.
    @VisibleForTesting
    String named(final ResolvedMethod method, final NameError found) {
        return Signatures.of(method) + ": " + found.getMessage();
    }

    // The argument of a default is a part of a target in the tree, but no object that properties can fill.
    @VisibleForTesting
    NameError noProperty(final Fill fill) {
        return new NameError(
                fill.getSubject(), "the target '" + join(".", fill.getTargetPath()) + "' is not a property");
    }

    // The place of the first declaration of each target path.
    @VisibleForTesting
    Map<String, Subject> subjectsOf(final MethodDirectives directives) {
        final var subjects = new LinkedHashMap<String, Subject>();
        directives.getBinds().forEach(bind -> subjects.putIfAbsent(join(".", bind.getTargetPath()), bind.getSubject()));
        directives
                .getIgnoredTargets()
                .forEach(ignored -> subjects.putIfAbsent(join(".", ignored.getPath()), ignored.getSubject()));
        directives.getFills().forEach(fill -> subjects.putIfAbsent(join(".", fill.getTargetPath()), fill.getSubject()));
        return subjects;
    }

    @VisibleForTesting
    MethodInputs inputsOf(final MethodDirectives directives, final ResolveCtx resolveCtx) {
        final var parameters = directives.getMethod().getMethod().getParameters();
        final var unnamed = parameterNames.unknown(directives.getMethod().getMethod());
        return new MethodInputs(range(0, parameters.size())
                .mapToObj(index -> inputOf(directives, parameters.get(index), index, resolveCtx)
                        .withUnnamed(unnamed))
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
                        .isPresent(),
                Optional.empty());
    }
}
