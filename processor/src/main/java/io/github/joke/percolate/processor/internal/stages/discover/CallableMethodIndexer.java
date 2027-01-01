package io.github.joke.percolate.processor.internal.stages.discover;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.processor.model.FieldReceiver;
import io.github.joke.percolate.processor.model.UsedType;
import io.github.joke.percolate.spi.method.Receiver;
import io.github.joke.percolate.spi.method.ThisReceiver;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// The thin javax.lang.model leaf of callable-method discovery: it enumerates the members of a mapper type and of its
// used types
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

    // The methods of the mapper and of each used type. The receiver carries the position in uses, so the order of this
    // list has no meaning.
    @VisibleForTesting
    List<CandidateDescriptor> index(final TypeElement mapperType, final List<UsedType> usedTypes) {
        return concat(
                        members(mapperType, mapperType, ThisReceiver.INSTANCE),
                        range(0, usedTypes.size())
                                .boxed()
                                .flatMap(index -> usedMembers(mapperType, usedTypes.get(index), index + 1)))
                .collect(toUnmodifiableList());
    }

    // The methods of the used type at position (one-based) in uses.
    @VisibleForTesting
    Stream<CandidateDescriptor> usedMembers(final TypeElement mapperType, final UsedType used, final int position) {
        return members(mapperType, used.getType(), new FieldReceiver(used.getFieldName(), position));
    }

    @VisibleForTesting
    Stream<CandidateDescriptor> members(
            final TypeElement mapperType, final TypeElement container, final Receiver receiver) {
        return elements.getAllMembers(container).stream()
                .filter(ExecutableElement.class::isInstance)
                .map(ExecutableElement.class::cast)
                .map(method -> describe(mapperType, container, method, receiver));
    }

    @VisibleForTesting
    CandidateDescriptor describe(
            final TypeElement mapperType,
            final TypeElement container,
            final ExecutableElement method,
            final Receiver receiver) {
        final var resolved = signatures.resolve(container, method);
        return new CandidateDescriptor(
                method.getKind(),
                method.getSimpleName().toString(),
                method.getParameters().size(),
                enclosingIsObject(method),
                resolved.getReturnType(),
                resolved,
                receiver,
                method.getModifiers(),
                elements.getPackageOf(method).equals(elements.getPackageOf(mapperType)));
    }

    @VisibleForTesting
    boolean enclosingIsObject(final ExecutableElement method) {
        final var enclosing = method.getEnclosingElement();
        return enclosing instanceof TypeElement
                && OBJECT_FQN.equals(
                        ((TypeElement) enclosing).getQualifiedName().toString());
    }
}
