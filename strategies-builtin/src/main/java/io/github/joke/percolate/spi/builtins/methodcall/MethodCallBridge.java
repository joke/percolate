package io.github.joke.percolate.spi.builtins.methodcall;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.CallableMethods;
import io.github.joke.percolate.spi.Decline;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.IncomingValues;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Weights.STEP;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;

// Gives a target type by calling a method that returns it: one rule for each method, with one premise for each
// parameter, in the order of the declaration. The one parameter without @Ambient gets the source; a parameter with
// @Ambient names the ambient value that it needs. A named method without a source gets each parameter without
// @Ambient from the parameter of the mapper method with the same name. The strategy reads @Ambient itself, because it
// belongs to the
// built-in
// annotations. The engine refuses a call whose result does not fit, and a call that would never end.
@AutoService(Extension.class)
@NoArgsConstructor
public final class MethodCallBridge implements ExpansionStrategy {

    private static final int NON_AMBIENT_PARAM_COUNT = 1;

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var callableMethods = ctx.callableMethods();
        if (callableMethods == null) {
            return Stream.empty();
        }
        return goal.using()
                .map(name -> named(name, goal.hasNamedArguments(), callableMethods, ctx))
                .orElseGet(() -> producing(goal, callableMethods, ctx));
    }

    @VisibleForTesting
    Stream<Answer> producing(final Goal goal, final CallableMethods methods, final ResolveCtx ctx) {
        final var found = methods.producing(goal.target().getType())
                .filter(candidate -> isBridgeable(candidate, goal.target().getType(), ctx))
                .collect(toUnmodifiableList());
        return found.isEmpty()
                ? goal.source().stream().map(source -> missing(source, goal.target()))
                : found.stream().map(candidate -> ruleFor(candidate, false, ctx));
    }

    // No method gives the target. A method that takes the source is the route that the author can add.
    @VisibleForTesting
    Answer missing(final TypeUse source, final TypeUse target) {
        return Decline.of(
                        "a method of the mapper", "no method takes " + source.text() + " and returns " + target.text())
                .correcting("Add a method such as '" + target.text() + " convert(" + source.text() + " source)'");
    }

    // Each method with the name that can take the arguments, whatever it returns: the engine converts the result. A
    // source is one argument; without one, the names of the parameters say what the method gets.
    @VisibleForTesting
    Stream<Answer> named(final String name, final boolean byName, final CallableMethods methods, final ResolveCtx ctx) {
        final var named = methods.named(name).collect(toUnmodifiableList());
        final var usable = named.stream()
                .filter(candidate -> takesArguments(candidate, byName))
                .collect(toUnmodifiableList());
        return usable.isEmpty()
                ? named.stream().map(candidate -> wrongParameters(name, byName, candidate))
                : usable.stream().map(candidate -> ruleFor(candidate, byName, ctx));
    }

    @VisibleForTesting
    boolean takesArguments(final MethodCandidate candidate, final boolean byName) {
        return byName
                ? nonAmbientParameterCount(candidate.getMethod().getMethod()) > 0
                : hasOneMappedParameter(candidate);
    }

    @VisibleForTesting
    boolean hasOneMappedParameter(final MethodCandidate candidate) {
        return nonAmbientParameterCount(candidate.getMethod().getMethod()) == NON_AMBIENT_PARAM_COUNT;
    }

    @VisibleForTesting
    Answer wrongParameters(final String name, final boolean byName, final MethodCandidate candidate) {
        final var method = candidate.getMethod().getMethod();
        final var needed = byName
                ? "at least one mapped parameter, and '" + method + "' has none without @Ambient"
                : "exactly one mapped parameter, and '" + method + "' has " + nonAmbientParameterCount(method)
                        + " parameters without @Ambient";
        final var text = "using = \"" + name + "\": the method must have " + needed;
        return Refusal.at(place -> Optional.of(text));
    }

    // A candidate bridges when exactly one of its parameters is non-ambient and its return type feeds the target.
    @VisibleForTesting
    boolean isBridgeable(final MethodCandidate candidate, final TypeMirror targetType, final ResolveCtx ctx) {
        final var method = candidate.getMethod();
        return hasOneMappedParameter(candidate) && ctx.isAssignable(method.getReturnType(), targetType);
    }

    @VisibleForTesting
    long nonAmbientParameterCount(final ExecutableElement method) {
        return method.getParameters().stream()
                .filter(param -> ambientKey(param).isEmpty())
                .count();
    }

    // The binding key @Ambient publishes for param: its own name, or the annotation's override.
    @VisibleForTesting
    Optional<String> ambientKey(final VariableElement param) {
        final var ambient = param.getAnnotation(Ambient.class);
        if (ambient == null) {
            return Optional.empty();
        }
        return Optional.of(ambient.value().isEmpty() ? param.getSimpleName().toString() : ambient.value());
    }

    @VisibleForTesting
    Rule ruleFor(final MethodCandidate candidate, final boolean byName, final ResolveCtx ctx) {
        final var method = candidate.getMethod();
        final var params = method.getMethod().getParameters();
        final var premises = range(0, params.size())
                .mapToObj(index ->
                        premiseFor(params.get(index), method.getParameterTypes().get(index), byName, ctx))
                .collect(toUnmodifiableList());
        return Rule.of(CALL, labelOf(candidate), STEP, renderCodegen(candidate, premises), premises)
                .calling(candidate)
                .returning(ctx.typeUse(method.getReturnType(), method.getMethod()));
    }

    @VisibleForTesting
    String labelOf(final MethodCandidate candidate) {
        return candidate.getMethod().getMethod().getSimpleName() + "(…)";
    }

    @VisibleForTesting
    Premise premiseFor(final VariableElement param, final TypeMirror type, final boolean byName, final ResolveCtx ctx) {
        final var name = param.getSimpleName().toString();
        final var use = ctx.typeUse(type, param);
        return ambientKey(param)
                .map(key -> Premise.named(name, use, key))
                .orElseGet(() -> byName ? Premise.input(name, use) : Premise.from(name, use));
    }

    @VisibleForTesting
    OperationCodegen renderCodegen(final MethodCandidate candidate, final List<Premise> premises) {
        final var receiver = candidate.getReceiver().asExpression();
        final var method = candidate.getMethod();
        final var methodName = method.getMethod().getSimpleName().toString();
        final var premiseNames = premises.stream().map(Premise::getName).collect(toUnmodifiableList());
        return inputs -> renderCall(receiver, methodName, premiseNames, inputs);
    }

    // CodeBlock.joining is JavaPoet's own collector, not Collectors.joining, which is already static-imported
    // here under the same simple name.
    @SuppressWarnings("PMD.UseStaticImports")
    @VisibleForTesting
    CodeBlock renderCall(
            final CodeBlock receiver,
            final String methodName,
            final List<String> premiseNames,
            final IncomingValues inputs) {
        final var args = premiseNames.stream().map(inputs::byName).collect(CodeBlock.joining(", "));
        return CodeBlock.of("$L$Z.$N($L)", receiver, methodName, args);
    }
}
