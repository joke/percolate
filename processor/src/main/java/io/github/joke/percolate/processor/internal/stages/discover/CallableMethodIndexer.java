package io.github.joke.percolate.processor.internal.stages.discover;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import jakarta.inject.Inject;
import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// The thin javax.lang.model leaf of callable-method discovery: it enumerates a mapper type's members
// (Elements.getAllMembers), keeps the executable ones, and projects each into a plain CandidateDescriptor,
// resolving the declared-on-Object flag against the enclosing type's qualified name here so the
// CallableMethodFilter needs no javax comparison. Covered end-to-end by the compile-based feature-e2e layer,
// not by a unit-test javac substrate.
@CoverageIgnore
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class CallableMethodIndexer {

    private static final String OBJECT_FQN = "java.lang.Object";

    private final Elements elements;
    private final SignatureResolver signatures;

    @VisibleForTesting
    List<CandidateDescriptor> index(final TypeElement mapperType) {
        return elements.getAllMembers(mapperType).stream()
                .filter(ExecutableElement.class::isInstance)
                .map(ExecutableElement.class::cast)
                .map(method -> describe(mapperType, method))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    CandidateDescriptor describe(final TypeElement mapperType, final ExecutableElement method) {
        final var resolved = signatures.resolve(mapperType, method);
        return new CandidateDescriptor(
                method.getKind(),
                method.getParameters().size(),
                enclosingIsObject(method),
                resolved.getReturnType(),
                resolved);
    }

    @VisibleForTesting
    boolean enclosingIsObject(final ExecutableElement method) {
        final var enclosing = method.getEnclosingElement();
        return enclosing instanceof TypeElement
                && OBJECT_FQN.equals(
                        ((TypeElement) enclosing).getQualifiedName().toString());
    }
}
