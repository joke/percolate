package io.github.joke.percolate.builtins.methodcall;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Decline;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.method.CallParameter;
import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.method.MethodCandidate;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.type.TypeUse.nonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// Gives a target type by calling a method that returns it: one rule for each method, with one premise for each
// parameter, in the order of the declaration. The one parameter without a key gets the source; a parameter with a key
// takes the inherited value with this name. A named method without a source gets each parameter without a key from the
// parameter of the mapper method with the same name. The engine refuses a call whose result does not fit, and a call
// that would never end.
@AutoService(Extension.class)
@NoArgsConstructor
public final class MethodCallBridge implements RuleStrategy {

    private static final int MAPPED_PARAM_COUNT = 1;

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var callableMethods = ctx.callableMethods();
        return goal.using()
                .map(name -> named(name, goal.hasNamedArguments(), callableMethods, ctx))
                .orElseGet(() -> producing(goal, callableMethods, ctx));
    }

    @VisibleForTesting
    Stream<Answer> producing(final Goal goal, final CallableMethods methods, final ResolveCtx ctx) {
        final var found = methods.producing(goal.target())
                .filter(candidate -> isBridgeable(candidate, goal.target(), ctx))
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
        return byName ? mappedParameterCount(candidate) > 0 : hasOneMappedParameter(candidate);
    }

    @VisibleForTesting
    boolean hasOneMappedParameter(final MethodCandidate candidate) {
        return mappedParameterCount(candidate) == MAPPED_PARAM_COUNT;
    }

    @VisibleForTesting
    Answer wrongParameters(final String name, final boolean byName, final MethodCandidate candidate) {
        final var method = candidate.getMethod().getMethod();
        final var needed = byName
                ? "at least one mapped parameter, and '" + method + "' has none without @Ambient"
                : "exactly one mapped parameter, and '" + method + "' has " + mappedParameterCount(candidate)
                        + " parameters without @Ambient";
        final var text = "using = \"" + name + "\": the method must have " + needed;
        return Refusal.at(place -> Optional.of(text));
    }

    // A candidate bridges when exactly one of its parameters is non-ambient and its return type feeds the target.
    @VisibleForTesting
    boolean isBridgeable(final MethodCandidate candidate, final TypeUse targetType, final ResolveCtx ctx) {
        final var method = candidate.getMethod();
        return hasOneMappedParameter(candidate) && ctx.isAssignableType(nonNull(method.getReturnType()), targetType);
    }

    // The parameters that take no inherited value.
    @VisibleForTesting
    long mappedParameterCount(final MethodCandidate candidate) {
        return candidate.getParameters().stream()
                .filter(parameter -> parameter.getKey().isEmpty())
                .count();
    }

    @VisibleForTesting
    Rule ruleFor(final MethodCandidate candidate, final boolean byName, final ResolveCtx ctx) {
        final var method = candidate.getMethod();
        final var premises = candidate.getParameters().stream()
                .map(parameter -> premiseFor(parameter, byName))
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
    Premise premiseFor(final CallParameter parameter, final boolean byName) {
        final var name = parameter.getName();
        final var type = parameter.getType();
        return parameter
                .getKey()
                .map(key -> Premise.named(name, type, key))
                .orElseGet(() -> byName ? Premise.input(name, type) : Premise.from(name, type));
    }

    @VisibleForTesting
    Codegen renderCodegen(final MethodCandidate candidate, final List<Premise> premises) {
        final var receiver = candidate.getReceiver().asExpression();
        final var method = candidate.getMethod();
        final var methodName = method.getMethod().getSimpleName().toString();
        final var premiseNames = premises.stream().map(Premise::getName).collect(toUnmodifiableList());
        return code -> renderCall(receiver, methodName, premiseNames, code);
    }

    // CodeBlock.joining is JavaPoet's own collector, not Collectors.joining, which is already static-imported
    // here under the same simple name.
    @SuppressWarnings("PMD.UseStaticImports")
    @VisibleForTesting
    CodeBlock renderCall(
            final CodeBlock receiver,
            final String methodName,
            final List<String> premiseNames,
            final CodeContext code) {
        final var args = premiseNames.stream().map(code::value).collect(CodeBlock.joining(", "));
        return CodeBlock.of("$L$Z.$N($L)", receiver, methodName, args);
    }
}
