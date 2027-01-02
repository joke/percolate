package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.method.ThisReceiver;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static javax.lang.model.element.ElementKind.METHOD;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.element.Modifier.PRIVATE;
import static javax.lang.model.element.Modifier.PROTECTED;
import static javax.lang.model.element.Modifier.PUBLIC;
import static javax.lang.model.element.Modifier.STATIC;

// The pure decision half of callable-method discovery: from plain CandidateDescriptors it keeps the non-Object
// methods and hands them to an IndexCallableMethods view. Arity — including any @Ambient-parameter adjustment —
// is entirely a strategy concern (design D7 of change decouple-engine-from-strategy-semantics: the processor
// reads no user-facing annotation); MethodCallBridge filters its own non-ambient parameter count on the
// candidates this index offers. It interrogates no javax.lang.model value beyond CandidateDescriptor's own
// plain fields, so it unit-tests on plain descriptors.
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class CallableMethodFilter {

    private final Types types;
    private final SharedSignatures signatures;
    private final CallParameters parameters;
    private final CallResults results;

    @VisibleForTesting
    CallableMethods filter(final MapperContext ctx, final List<CandidateDescriptor> descriptors) {
        final var declared =
                descriptors.stream().filter(this::isCallable).distinct().collect(toUnmodifiableList());
        final var callable = withoutRepetition(declared);
        // Per candidate: two containers can inherit one method with different parameter types.
        final var all = callable.stream()
                .collect(toUnmodifiableMap(identity(), candidate -> declarations(candidate, declared)));
        final var read = callable.stream()
                .collect(toUnmodifiableMap(
                        identity(),
                        candidate -> parameters.of(ctx, candidate.getMethod(), requireNonNull(all.get(candidate)))));
        final var result = callable.stream()
                .collect(toUnmodifiableMap(
                        identity(),
                        candidate -> results.of(ctx, candidate.getMethod(), requireNonNull(all.get(candidate)))));
        final var unnamed = callable.stream()
                .collect(toUnmodifiableMap(
                        identity(),
                        candidate -> parameters.unnamed(
                                ctx,
                                candidate.getReceiver(),
                                candidate.getMethod(),
                                requireNonNull(all.get(candidate)))));
        final var named = callable.stream()
                .map(CandidateDescriptor::getMethod)
                .distinct()
                .filter(method -> parameters.isOnlyByName(ctx, method))
                .collect(toUnmodifiableSet());
        return new IndexCallableMethods(
                callable,
                candidate -> requireNonNull(read.get(candidate)),
                candidate -> requireNonNull(result.get(candidate)),
                candidate -> requireNonNull(unnamed.get(candidate)),
                named::contains,
                types);
    }

    // All declarations of the method of candidate in its container, whether or not they stay candidates.
    @VisibleForTesting
    List<ResolvedMethod> declarations(final CandidateDescriptor candidate, final List<CandidateDescriptor> declared) {
        return declared.stream()
                .filter(other -> other.getReceiver().equals(candidate.getReceiver()))
                .map(CandidateDescriptor::getMethod)
                .filter(method -> signatures.isSame(candidate.getMethod(), method))
                .collect(toUnmodifiableList());
    }

    // The names of the methods that can be called, for a proposal for an unknown name.
    @VisibleForTesting
    List<String> names(final List<CandidateDescriptor> descriptors) {
        return descriptors.stream()
                .filter(this::isCallable)
                .map(CandidateDescriptor::getName)
                .distinct()
                .collect(toUnmodifiableList());
    }

    // The methods with a body or a generated body that the generated class cannot call.
    @VisibleForTesting
    List<ResolvedMethod> unusable(final List<CandidateDescriptor> descriptors) {
        return descriptors.stream()
                .filter(this::isMethod)
                .filter(descriptor -> !isAccessible(descriptor))
                .map(CandidateDescriptor::getMethod)
                .distinct()
                .collect(toUnmodifiableList());
    }

    // The methods with a body. Percolate does not generate them.
    @VisibleForTesting
    List<ResolvedMethod> implemented(final List<CandidateDescriptor> descriptors) {
        return descriptors.stream()
                .filter(this::isMethod)
                .filter(descriptor -> !descriptor.getModifiers().contains(ABSTRACT))
                .map(CandidateDescriptor::getMethod)
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isMethod(final CandidateDescriptor descriptor) {
        return descriptor.getKind() == METHOD && !descriptor.isEnclosingIsObject();
    }

    @VisibleForTesting
    boolean isCallable(final CandidateDescriptor descriptor) {
        return isMethod(descriptor) && isAccessible(descriptor);
    }

    // Whether the generated class can call this instance method. It extends the mapper, so it can also call a protected
    // method of the mapper itself.
    @VisibleForTesting
    boolean isAccessible(final CandidateDescriptor descriptor) {
        final var modifiers = descriptor.getModifiers();
        return !modifiers.contains(STATIC) && !modifiers.contains(PRIVATE) && isVisible(descriptor);
    }

    @VisibleForTesting
    boolean isVisible(final CandidateDescriptor descriptor) {
        return descriptor.getModifiers().contains(PUBLIC) || descriptor.isSamePackage() || isOwnProtected(descriptor);
    }

    @VisibleForTesting
    boolean isOwnProtected(final CandidateDescriptor descriptor) {
        return descriptor.getReceiver() instanceof ThisReceiver
                && descriptor.getModifiers().contains(PROTECTED);
    }

    // A type can inherit one method through two interfaces. A call has only one form then, so the method is one
    // candidate, and of its declarations the one that the mapper implements. Methods with different names or receivers
    // all stay: only the cost selects between them.
    @VisibleForTesting
    List<CandidateDescriptor> withoutRepetition(final List<CandidateDescriptor> candidates) {
        return candidates.stream()
                .collect(groupingBy(CandidateDescriptor::getReceiver, LinkedHashMap::new, toUnmodifiableList()))
                .values()
                .stream()
                .flatMap(this::oneOfEach)
                .collect(toUnmodifiableList());
    }

    // The candidates of one receiver.
    @VisibleForTesting
    Stream<CandidateDescriptor> oneOfEach(final List<CandidateDescriptor> candidates) {
        final var byMethod =
                candidates.stream().collect(toUnmodifiableMap(CandidateDescriptor::getMethod, candidate -> candidate));
        final var methods =
                candidates.stream().map(CandidateDescriptor::getMethod).collect(toUnmodifiableList());
        return signatures.groups(methods).stream()
                .flatMap(declarations ->
                        signatures.satisfyingAll(declarations).map(List::of).orElse(declarations).stream())
                .map(byMethod::get);
    }
}
