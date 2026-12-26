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

    @VisibleForTesting
    CallableMethods filter(final List<CandidateDescriptor> descriptors) {
        final var callable =
                descriptors.stream().filter(this::isCallable).distinct().collect(toUnmodifiableList());
        return new IndexCallableMethods(withoutRepetition(callable), types);
    }

    @VisibleForTesting
    boolean isCallable(final CandidateDescriptor descriptor) {
        return descriptor.getKind() == METHOD && !descriptor.isEnclosingIsObject() && isAccessible(descriptor);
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
    // candidate. Methods with different names or receivers all stay: only the cost selects between them.
    @VisibleForTesting
    List<CandidateDescriptor> withoutRepetition(final List<CandidateDescriptor> candidates) {
        final var kept = new ArrayList<CandidateDescriptor>();
        candidates.stream()
                .filter(candidate -> kept.stream().noneMatch(earlier -> isSameCall(earlier, candidate)))
                .forEach(kept::add);
        return List.copyOf(kept);
    }

    @VisibleForTesting
    boolean isSameCall(final CandidateDescriptor first, final CandidateDescriptor second) {
        return first.getReceiver().equals(second.getReceiver())
                && first.getName().equals(second.getName())
                && isSameSignature(first, second);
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
