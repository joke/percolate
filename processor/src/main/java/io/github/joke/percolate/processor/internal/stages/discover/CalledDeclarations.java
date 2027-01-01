package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.method.Receiver;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.method.ThisReceiver;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.element.Modifier.ABSTRACT;

// A type can inherit one method that percolate calls from two supertypes. No value satisfies two different
// annotations at a parameter, so percolate must not select one declaration. The error is not at a call, because the
// selected declaration decides if there is a call at all.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class CalledDeclarations {

    private final SharedSignatures signatures;
    private final CallParameters parameters;
    private final CallableMethodFilter filter;

    @VisibleForTesting
    void check(final MapperContext ctx, final List<CandidateDescriptor> descriptors) {
        descriptors.stream()
                .filter(filter::isCallable)
                .distinct()
                .collect(groupingBy(
                        CandidateDescriptor::getReceiver,
                        LinkedHashMap::new,
                        mapping(CandidateDescriptor::getMethod, toUnmodifiableList())))
                .forEach((receiver, methods) -> check(ctx, receiver, methods));
    }

    // The methods of one receiver.
    @VisibleForTesting
    void check(final MapperContext ctx, final Receiver receiver, final List<ResolvedMethod> methods) {
        signatures.groups(methods).stream()
                .filter(declarations -> !isLeftToTheMapper(receiver, declarations))
                .filter(declarations -> !sayTheSame(ctx, declarations))
                .forEach(declarations -> report(ctx, receiver, declarations.get(0)));
    }

    // The abstract methods of the mapper have a stricter rule of their own, which reports them already.
    @VisibleForTesting
    boolean isLeftToTheMapper(final Receiver receiver, final List<ResolvedMethod> declarations) {
        return receiver instanceof ThisReceiver
                && declarations.stream()
                        .allMatch(method -> method.getMethod().getModifiers().contains(ABSTRACT));
    }

    // The names of the parameters are no part of it: only a call by name uses them.
    @VisibleForTesting
    boolean sayTheSame(final MapperContext ctx, final List<ResolvedMethod> declarations) {
        return declarations.size() == 1
                || declarations.stream()
                                .map(method ->
                                        List.of(parameters.keys(ctx, method), parameters.isOnlyByName(ctx, method)))
                                .distinct()
                                .count()
                        == 1;
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final Receiver receiver, final ResolvedMethod method) {
        final var type = ctx.containerOf(receiver).getQualifiedName();
        final var text = "'" + Signatures.of(method) + "' is declared by two supertypes of " + type
                + " with different mapping declarations. Declare the method in " + type;
        ctx.report(error(none(), text).asPermanent());
    }
}
