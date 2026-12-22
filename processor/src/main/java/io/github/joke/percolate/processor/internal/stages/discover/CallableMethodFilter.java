package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.spi.CallableMethods;
import io.github.joke.percolate.spi.ThisReceiver;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.ElementKind.METHOD;
import static javax.lang.model.element.Modifier.PRIVATE;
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

    @VisibleForTesting
    CallableMethods filter(final List<CandidateDescriptor> descriptors) {
        final var callable =
                descriptors.stream().filter(this::isCallable).distinct().collect(toUnmodifiableList());
        return new IndexCallableMethods(applyPrecedence(callable), types);
    }

    @VisibleForTesting
    boolean isCallable(final CandidateDescriptor descriptor) {
        return descriptor.getKind() == METHOD
                && !descriptor.isEnclosingIsObject()
                && (isOwn(descriptor) || isAccessible(descriptor));
    }

    @VisibleForTesting
    boolean isOwn(final CandidateDescriptor descriptor) {
        return descriptor.getReceiver() instanceof ThisReceiver;
    }

    // Whether the generated class can call this instance method of a used type.
    @VisibleForTesting
    boolean isAccessible(final CandidateDescriptor descriptor) {
        final var modifiers = descriptor.getModifiers();
        return !modifiers.contains(STATIC)
                && !modifiers.contains(PRIVATE)
                && (modifiers.contains(PUBLIC) || descriptor.isSamePackage());
    }

    // A method of a used type is dropped when an earlier method has the same parameter and return types. The methods
    // of the mapper itself all stay.
    @VisibleForTesting
    List<CandidateDescriptor> applyPrecedence(final List<CandidateDescriptor> ordered) {
        final var kept = new ArrayList<CandidateDescriptor>();
        ordered.forEach(candidate -> keepUnlessShadowed(kept, candidate));
        return List.copyOf(kept);
    }

    @VisibleForTesting
    void keepUnlessShadowed(final List<CandidateDescriptor> kept, final CandidateDescriptor candidate) {
        if (isOwn(candidate) || kept.stream().noneMatch(earlier -> isSameSignature(earlier, candidate))) {
            kept.add(candidate);
        }
    }

    @VisibleForTesting
    boolean isSameSignature(final CandidateDescriptor first, final CandidateDescriptor second) {
        final var firstParameters = first.getMethod().getParameterTypes();
        final var secondParameters = second.getMethod().getParameterTypes();
        return firstParameters.size() == secondParameters.size()
                && types.isSameType(first.getReturnType(), second.getReturnType())
                && range(0, firstParameters.size())
                        .allMatch(i -> types.isSameType(firstParameters.get(i), secondParameters.get(i)));
    }
}
