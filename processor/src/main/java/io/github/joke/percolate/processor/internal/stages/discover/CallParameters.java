package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.processor.internal.stages.RecordingNullabilityResolver;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.method.CallParameter;
import io.github.joke.percolate.spi.method.Receiver;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.Modifiability;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.Visibility.INHERITED;
import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.type.TypeKind.WILDCARD;

// Describes the parameters of a method that percolate can call (design D5 of change
// move-shared-decisions-into-engine), so that no strategy reads an annotation of a parameter.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class CallParameters {

    private final GuardedReaders readers;
    private final NullabilityResolver nullness;
    private final ParameterNames names;

    // Whether the readers declare that only a mapping that names the method calls it.
    @VisibleForTesting
    boolean isOnlyByName(final MapperContext ctx, final ResolvedMethod method) {
        return readers.callable(ctx, method).isOnlyByName();
    }

    // The key of each parameter, by its position.
    @VisibleForTesting
    List<Optional<String>> keys(final MapperContext ctx, final ResolvedMethod method) {
        final var declared = readers.callable(ctx, method).getScopeInputs();
        return method.getMethod().getParameters().stream()
                .map(parameter -> key(parameter, declared))
                .collect(toUnmodifiableList());
    }

    // Why a call cannot use the names of the parameters. A class file without names comes first, because there is
    // nothing to compare then.
    @VisibleForTesting
    Optional<String> unnamed(
            final MapperContext ctx,
            final Receiver receiver,
            final ResolvedMethod method,
            final List<ResolvedMethod> declarations) {
        return unknown(declarations).or(() -> differing(ctx, receiver, method, declarations));
    }

    // Sorted, so that the order of the declarations has no meaning.
    @VisibleForTesting
    Optional<String> unknown(final List<ResolvedMethod> declarations) {
        return declarations.stream()
                .map(declaration -> names.unknown(declaration.getMethod()))
                .flatMap(Optional::stream)
                .sorted()
                .findFirst();
    }

    @VisibleForTesting
    Optional<String> differing(
            final MapperContext ctx,
            final Receiver receiver,
            final ResolvedMethod method,
            final List<ResolvedMethod> declarations) {
        final var keys = keys(ctx, method);
        // A parameter with a key does not get its value by its name.
        final var differs = range(0, keys.size())
                .filter(index -> keys.get(index).isEmpty())
                .anyMatch(index -> haveDifferentNames(declarations, index));
        return differs
                ? Optional.of("the parameters of '" + Signatures.of(method) + "' have different names in "
                        + declaringTypes(declarations) + ". Declare the method in "
                        + ctx.containerOf(receiver).getQualifiedName())
                : Optional.empty();
    }

    @VisibleForTesting
    boolean haveDifferentNames(final List<ResolvedMethod> declarations, final int index) {
        return declarations.stream()
                        .map(declaration -> declaration
                                .getMethod()
                                .getParameters()
                                .get(index)
                                .getSimpleName()
                                .toString())
                        .distinct()
                        .count()
                > 1;
    }

    @VisibleForTesting
    String declaringTypes(final List<ResolvedMethod> declarations) {
        return declarations.stream()
                .map(declaration -> String.valueOf(declaration.getMethod().getEnclosingElement()))
                .sorted()
                .collect(joining(" and "));
    }

    // The declarations are all that the type has of this method, the described one too.
    @VisibleForTesting
    List<CallParameter> of(
            final MapperContext ctx, final ResolvedMethod method, final List<ResolvedMethod> declarations) {
        final var declared = readers.callable(ctx, method).getScopeInputs();
        final var recording = new RecordingNullabilityResolver(nullness, ctx);
        final var parameters = method.getMethod().getParameters();
        return range(0, parameters.size())
                .mapToObj(index -> withAgreedType(
                        parameter(
                                recording,
                                parameters.get(index),
                                method.getParameterTypes().get(index),
                                declared),
                        declaredUses(recording, declarations, index)))
                .collect(toUnmodifiableList());
    }

    // The type of the parameter at index, as each declaration writes it.
    @VisibleForTesting
    List<TypeUse> declaredUses(
            final NullabilityResolver resolver, final List<ResolvedMethod> declarations, final int index) {
        return declarations.stream()
                .map(declaration -> resolver.resolve(
                        declaration.getParameterTypes().get(index),
                        declaration.getMethod().getParameters().get(index)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    CallParameter withAgreedType(final CallParameter described, final List<TypeUse> declared) {
        return new CallParameter(described.getName(), agreed(described.getType(), declared), described.getKey());
    }

    // A mark counts only if each declaration has one at the same place: a method without it can change its argument,
    // and a collection that can be changed satisfies every declaration.
    @VisibleForTesting
    TypeUse agreed(final TypeUse kept, final List<TypeUse> declared) {
        return combined(kept, declared, this::mark);
    }

    @VisibleForTesting
    Modifiability mark(final TypeUse kept, final List<TypeUse> declared) {
        return declared.stream().anyMatch(use -> !use.isUnmodifiable()) ? MODIFIABLE : kept.getModifiability();
    }

    // The kept type, with the mark that the rule gives at each place from what the declarations write there.
    @VisibleForTesting
    TypeUse combined(
            final TypeUse kept,
            final List<TypeUse> declared,
            final BiFunction<TypeUse, List<TypeUse>, Modifiability> rule) {
        final var arguments = range(0, kept.getArguments().size())
                .mapToObj(index -> combined(kept.argument(index), parts(kept.argument(index), declared, index), rule))
                .collect(toUnmodifiableList());
        return new TypeUse(kept.getType(), kept.getNullness(), arguments, rule.apply(kept, declared));
    }

    // The part at index of each declaration. The same type can be written with fewer parts, as ? is for
    // ? extends Object; a part that is not written has no mark.
    @VisibleForTesting
    List<TypeUse> parts(final TypeUse kept, final List<TypeUse> declared, final int index) {
        final var unwritten = new TypeUse(kept.getType(), kept.getNullness(), List.of());
        return declared.stream()
                .map(use -> index < use.getArguments().size() ? comparable(kept, use.argument(index)) : unwritten)
                .collect(toUnmodifiableList());
    }

    // A result can be narrower than another one that has ? extends B at the part. The type that the kept declaration
    // writes there is then compared with B, and not with the wildcard, which cannot have a mark.
    @VisibleForTesting
    TypeUse comparable(final TypeUse kept, final TypeUse part) {
        return Optional.of(part)
                .filter(written -> kept.getType().getKind() != WILDCARD
                        && written.getType().getKind() == WILDCARD)
                .flatMap(written -> written.getArguments().stream().findFirst())
                .orElse(part);
    }

    @VisibleForTesting
    CallParameter parameter(
            final NullabilityResolver resolver,
            final VariableElement parameter,
            final TypeMirror type,
            final List<ScopeInputOverride> declared) {
        return new CallParameter(
                parameter.getSimpleName().toString(), resolver.resolve(type, parameter), key(parameter, declared));
    }

    // Only an inherited value is one that the parameter takes; each other parameter is mapped.
    @VisibleForTesting
    Optional<String> key(final VariableElement parameter, final List<ScopeInputOverride> declared) {
        return declared.stream()
                .filter(input -> input.getParameter().equals(parameter))
                .findFirst()
                .filter(input -> input.getVisibility() == INHERITED)
                .map(ScopeInputOverride::getName);
    }
}
