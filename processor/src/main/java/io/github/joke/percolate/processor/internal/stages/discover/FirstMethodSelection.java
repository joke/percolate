package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.ReverseDeclaration;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;

// Which abstract method of the mapper a reverse takes its declarations from. The types select it, and a name only
// selects between the methods whose types are right. Nullness does not select: the usual checks report it on the
// derived declarations.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class FirstMethodSelection {

    private static final int ONE = 1;

    private final Types types;
    private final MethodSources sources;
    private final CallableMethodIndexer indexer;
    private final CallableMethodFilter filter;

    @VisibleForTesting
    Selection select(
            final ReadMethod reverse,
            final ReverseDeclaration declaration,
            final List<ReadMethod> all,
            final MapperContext ctx) {
        final var taken = sources.types(reverse.getDirectives());
        if (taken.size() != ONE) {
            return failure("a method that is a reverse needs exactly one parameter that is not @Ambient");
        }
        final var wanted = new Wanted(reverse.getDirectives().getMethod().getReturnType(), taken.get(0));
        return declaration
                .getMethod()
                .map(name -> named(name, wanted, all, ctx))
                .orElseGet(() -> unnamed(wanted, all));
    }

    @VisibleForTesting
    Selection unnamed(final Wanted wanted, final List<ReadMethod> all) {
        final var candidates =
                all.stream().filter(method -> isCandidate(method, wanted)).collect(toUnmodifiableList());
        if (candidates.isEmpty()) {
            return failure("no method can be the first one. It is an abstract method of the mapper without @Reverse"
                    + " that takes " + wanted.getTakes() + " and returns " + wanted.getGives());
        }
        return candidates.size() == ONE
                ? success(candidates.get(0))
                : failure("more than one method can be the first one: " + listed(candidates)
                        + ". Name one, such as @Reverse(\""
                        + simpleName(candidates.get(0).getDirectives().getMethod())
                        + "\")");
    }

    @VisibleForTesting
    Selection named(final String name, final Wanted wanted, final List<ReadMethod> all, final MapperContext ctx) {
        final var methods = all.stream()
                .filter(method -> name.equals(simpleName(method.getDirectives().getMethod())))
                .collect(toUnmodifiableList());
        final var candidates =
                methods.stream().filter(method -> isCandidate(method, wanted)).collect(toUnmodifiableList());
        if (candidates.size() == ONE) {
            return success(candidates.get(0));
        }
        if (!candidates.isEmpty()) {
            return failure("more than one method '" + name + "' can be the first one: " + listed(candidates)
                    + ". Give one of them a different name");
        }
        return failure(methods.isEmpty() ? absent(name, ctx) : reasons(methods, wanted));
    }

    // A method with a body is none of the abstract ones.
    @VisibleForTesting
    String absent(final String name, final MapperContext ctx) {
        final var implemented = filter.implemented(indexer.index(ctx.getMapperType(), List.of())).stream()
                .anyMatch(method -> name.equals(simpleName(method)));
        return implemented
                ? "'" + name + "' has a body, so it declares nothing that can be reversed"
                : "the mapper has no abstract method '" + name + "'";
    }

    // Why each method with the name is no candidate.
    @VisibleForTesting
    String reasons(final List<ReadMethod> methods, final Wanted wanted) {
        return methods.stream()
                .map(method -> "'" + Signatures.of(method.getDirectives().getMethod()) + "' " + reason(method, wanted))
                .collect(joining(", and "));
    }

    @VisibleForTesting
    String reason(final ReadMethod method, final Wanted wanted) {
        if (!method.getReverses().isEmpty()) {
            return "is a reverse itself";
        }
        return sources.types(method.getDirectives()).size() == ONE
                ? "does not take " + wanted.getTakes() + " and return " + wanted.getGives()
                : "does not have exactly one parameter that is not @Ambient";
    }

    @VisibleForTesting
    boolean isCandidate(final ReadMethod method, final Wanted wanted) {
        final var taken = sources.types(method.getDirectives());
        return method.getReverses().isEmpty()
                && taken.size() == ONE
                && types.isSameType(taken.get(0), wanted.getTakes())
                && types.isSameType(method.getDirectives().getMethod().getReturnType(), wanted.getGives());
    }

    @VisibleForTesting
    String listed(final List<ReadMethod> methods) {
        return methods.stream()
                .map(method -> "'" + Signatures.of(method.getDirectives().getMethod()) + "'")
                .collect(joining(" and "));
    }

    @VisibleForTesting
    String simpleName(final ResolvedMethod method) {
        return method.getMethod().getSimpleName().toString();
    }

    @VisibleForTesting
    Selection success(final ReadMethod first) {
        return new Selection(Optional.of(first), Optional.empty());
    }

    @VisibleForTesting
    Selection failure(final String error) {
        return new Selection(Optional.empty(), Optional.of(error));
    }

    // The types of a first method: what it takes is what the reverse returns, and the other way around.
    @Value
    static class Wanted {
        TypeMirror takes;
        TypeMirror gives;
    }

    // The first method, or why there is none.
    @Value
    static class Selection {
        Optional<ReadMethod> first;
        Optional<String> error;
    }
}
