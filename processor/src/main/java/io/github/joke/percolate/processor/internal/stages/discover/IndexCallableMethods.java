package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.spi.method.CallParameter;
import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.method.MethodCandidate;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// The CallableMethods view over a mapper's callable candidates: .producing answers with the candidates whose
// return type is assignable to the demanded output and .named with those of a name, each invoked on its own receiver.
// Assignability is the one type question it asks, routed through Types.isAssignable — a single seam call a unit
// spec stubs while the return-type/output TypeMirrors stay opaque never-stubbed tokens.
// A method that is called only by its name is no answer to producing.
@RequiredArgsConstructor
final class IndexCallableMethods implements CallableMethods {

    private final List<CandidateDescriptor> candidates;
    private final Function<CandidateDescriptor, List<CallParameter>> parameters;
    private final Function<CandidateDescriptor, TypeUse> results;
    private final Function<CandidateDescriptor, Optional<String>> unnamed;
    private final Predicate<ResolvedMethod> onlyByName;
    private final Types types;

    @Override
    public Stream<MethodCandidate> producing(final TypeUse outputType) {
        return matching(candidate -> !onlyByName.test(candidate.getMethod())
                && types.isAssignable(candidate.getReturnType(), outputType.getType()));
    }

    @Override
    public Stream<MethodCandidate> named(final String name) {
        return matching(candidate -> candidate.getName().equals(name));
    }

    @VisibleForTesting
    Stream<MethodCandidate> matching(final Predicate<CandidateDescriptor> wanted) {
        return candidates.stream()
                .filter(wanted)
                .map(candidate -> new MethodCandidate(
                        candidate.getMethod(),
                        candidate.getReceiver(),
                        parameters.apply(candidate),
                        results.apply(candidate),
                        unnamed.apply(candidate)))
                .collect(toUnmodifiableList())
                .stream();
    }
}
