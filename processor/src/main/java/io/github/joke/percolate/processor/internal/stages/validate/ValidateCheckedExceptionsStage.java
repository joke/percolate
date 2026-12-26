package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.PlanBuilder;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.Premise.Kind.PRESENT;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// A method with a checked exception is called only where the generated code compiles: not in a lambda, and in a
// method that declares the exception. The check reads the plan, so it concerns only the method that would be used;
// another method with a higher cost does not take its place.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateCheckedExceptionsStage implements Stage {

    private final PlanBuilder planBuilder;

    @Override
    public void run(final MapperContext ctx) {
        final var resolveCtx = ctx.getResolveCtx();
        if (ctx.isMapperError() || resolveCtx == null) {
            return;
        }
        ctx.getPlans().stream()
                .filter(plan -> plan.getRoot().isReached())
                .forEach(plan -> check(ctx, plan, resolveCtx));
    }

    @VisibleForTesting
    void check(final MapperContext ctx, final MethodPlan plan, final ResolveCtx resolveCtx) {
        final var caller = plan.getMethod();
        problems(planBuilder.build(plan), caller, false, resolveCtx)
                .distinct()
                .forEach(problem -> ctx.report(
                        caller.getMethod(),
                        error(Subjects.of(caller.getMethod(), null, null), Signatures.of(caller) + ": " + problem)));
    }

    // Why the calls that value needs do not compile. deferred says that value is made in a lambda.
    @VisibleForTesting
    Stream<String> problems(
            final Expr value, final ResolvedMethod caller, final boolean deferred, final ResolveCtx ctx) {
        return value.getStep().stream().flatMap(step -> stepProblems(step, caller, deferred, ctx));
    }

    @VisibleForTesting
    Stream<String> stepProblems(
            final Expr.Step step, final ResolvedMethod caller, final boolean deferred, final ResolveCtx ctx) {
        final var premises = step.getRule().getPremises();
        final var calls =
                step.getRule().getCall().stream().flatMap(call -> problem(call, caller, deferred, ctx).stream());
        final var operands = range(0, step.getOperands().size())
                .boxed()
                .flatMap(index -> problems(
                        step.getOperands().get(index),
                        caller,
                        deferred || premises.get(index).isInLambda(),
                        ctx));
        final var scoped = premises.stream().filter(Premise::isScoped).collect(toUnmodifiableList());
        final var bodies = range(0, step.getBodies().size())
                .boxed()
                .flatMap(index -> problems(
                        step.getBodies().get(index).getResult(),
                        caller,
                        isLambda(scoped.get(index)) || deferred,
                        ctx));
        return concat(calls, concat(operands, bodies));
    }

    // Whether the body of the premise is the content of a lambda. The body of a branch is a part of the method itself.
    @VisibleForTesting
    boolean isLambda(final Premise premise) {
        return premise.getKind() == EACH || premise.getKind() == PRESENT;
    }

    @VisibleForTesting
    Optional<String> problem(
            final MethodCandidate call, final ResolvedMethod caller, final boolean deferred, final ResolveCtx ctx) {
        return call.getMethod().getThrownTypes().stream()
                .filter(thrown -> !isUnchecked(thrown, ctx))
                .filter(thrown -> deferred || !isDeclared(thrown, caller, ctx))
                .findFirst()
                .map(thrown -> message(call, caller, thrown, deferred));
    }

    @VisibleForTesting
    boolean isUnchecked(final TypeMirror thrown, final ResolveCtx ctx) {
        return Stream.of("java.lang.RuntimeException", "java.lang.Error")
                .anyMatch(name -> ctx.isAssignable(
                        thrown, requireNonNull(ctx.typeElementNamed(name)).asType()));
    }

    @VisibleForTesting
    boolean isDeclared(final TypeMirror thrown, final ResolvedMethod caller, final ResolveCtx ctx) {
        return caller.getThrownTypes().stream().anyMatch(declared -> ctx.isAssignable(thrown, declared));
    }

    @VisibleForTesting
    String message(
            final MethodCandidate call, final ResolvedMethod caller, final TypeMirror thrown, final boolean deferred) {
        final var start = "'" + Signatures.of(call.getMethod()) + "' declares the checked exception " + thrown;
        return deferred
                ? start + ", and the generated code calls it in a lambda, which cannot throw it. Catch the exception"
                        + " inside of the method"
                : start + ", which " + Signatures.of(caller) + " does not declare. Catch the exception inside of the"
                        + " method, or declare it on " + caller.getMethod().getSimpleName();
    }
}
