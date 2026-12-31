package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.ResolveCtx;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// The one rule of which of several candidates is the most specific one, as in Java: each parameter of the one is a
// subtype of that of the other, and not all are the same type. Parameters are compared by their names. Which candidates
// compete is decided by each caller.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class Specificity {

    private final Types types;

    // The candidates that no other one is more specific than. More than one is for the caller to decide.
    public <T> List<T> mostSpecific(
            final List<T> found, final Function<T, Map<String, TypeMirror>> parameters, final ResolveCtx ctx) {
        return found.stream()
                .filter(candidate -> found.stream()
                        .noneMatch(other -> isMoreSpecific(parameters.apply(other), parameters.apply(candidate), ctx)))
                .collect(toUnmodifiableList());
    }

    // Whether both have the same names, each with the same type.
    public boolean isSame(
            final Map<String, TypeMirror> first, final Map<String, TypeMirror> second, final ResolveCtx ctx) {
        return first.keySet().equals(second.keySet())
                && first.entrySet().stream()
                        .allMatch(parameter ->
                                ctx.isSameType(parameter.getValue(), requireNonNull(second.get(parameter.getKey()))));
    }

    // A subtype as the compiler sees it: an int is one of a long, and a raw List is none of a List<A>. No author needs
    // this comparison, so the seam has no question for it (design D4 of change narrow-type-seam).
    public boolean isSubtype(final TypeMirror type, final TypeMirror supertype) {
        return types.isSubtype(type, supertype);
    }

    @VisibleForTesting
    boolean isMoreSpecific(
            final Map<String, TypeMirror> first, final Map<String, TypeMirror> than, final ResolveCtx ctx) {
        return first.keySet().equals(than.keySet())
                && !isSame(first, than, ctx)
                && first.entrySet().stream()
                        .allMatch(parameter ->
                                isSubtype(parameter.getValue(), requireNonNull(than.get(parameter.getKey()))));
    }
}
