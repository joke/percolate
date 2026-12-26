package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Which type of a property that accepts more than one takes the source (design D4 of change accessible-members): the
// type of the source, then the most specific one that fits its value as in Java, then the one that a method gives from
// it. The order of the declarations has no effect, and cost never selects: more than one result is an ambiguity.
@NoArgsConstructor(onConstructor_ = @Inject)
public class Overloads {

    // The candidates that are left: one is the selection, more are an ambiguity, and none takes the source. The sources
    // are the types that the source can have, and the values those types without a presence around them.
    @VisibleForTesting
    List<TypeUse> select(
            final List<TypeUse> candidates,
            final List<TypeUse> sources,
            final List<TypeUse> values,
            final ResolveCtx ctx) {
        return Stream.<Supplier<List<TypeUse>>>of(
                        () -> matching(candidates, sources, ctx::isSameType),
                        () -> matching(candidates, values, ctx::isSameType),
                        () -> matching(candidates, values, (value, candidate) -> ctx.types()
                                .isSubtype(value, candidate)),
                        () -> matching(candidates, values, ctx::isAssignable))
                .map(tier -> mostSpecific(tier.get(), ctx))
                .filter(found -> !found.isEmpty())
                .findFirst()
                .orElseGet(() -> matching(
                        candidates,
                        concat(sources.stream(), values.stream()).collect(toUnmodifiableList()),
                        (source, candidate) -> converts(source, candidate, ctx)));
    }

    @VisibleForTesting
    List<TypeUse> matching(
            final List<TypeUse> candidates,
            final List<TypeUse> sources,
            final BiPredicate<TypeMirror, TypeMirror> fits) {
        return candidates.stream()
                .filter(candidate ->
                        sources.stream().anyMatch(source -> fits.test(source.getType(), candidate.getType())))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<TypeUse> mostSpecific(final List<TypeUse> found, final ResolveCtx ctx) {
        return found.stream()
                .filter(candidate ->
                        found.stream().noneMatch(other -> isMoreSpecific(other.getType(), candidate.getType(), ctx)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isMoreSpecific(final TypeMirror type, final TypeMirror than, final ResolveCtx ctx) {
        return !ctx.isSameType(type, than) && ctx.types().isSubtype(type, than);
    }

    // Whether a method of the mapper or of a used type takes the source and gives the candidate. The engine alone knows
    // which parameter of a method is ambient, so each parameter counts.
    @VisibleForTesting
    boolean converts(final TypeMirror source, final TypeMirror candidate, final ResolveCtx ctx) {
        final var methods = ctx.callableMethods();
        return methods != null
                && methods.producing(candidate).anyMatch(found -> found.getMethod().getParameterTypes().stream()
                        .anyMatch(parameter -> ctx.isAssignable(source, parameter)));
    }
}
