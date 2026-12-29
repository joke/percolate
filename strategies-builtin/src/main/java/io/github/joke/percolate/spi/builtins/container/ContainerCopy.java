package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.COPY;
import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.copyCode;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.isPassedOn;

// Copies a source container with the same content, so that a later change of one of them does not change the other one.
// The elements are passed on. The copy is the one of the target type, or else the one of the source type, so that a
// List stays a copy also as an Object. A source that can be null gets no copy, because the copy of
// null throws: the present value is copied.
//
// The clone of an Integer[] is an Integer[], and it throws if a Double is put into it. An
// array of a subtype thus gets no copy.
//
// A source that never changes is not copied for a target of the same type that is marked as unmodifiable.
//
@AutoService(Extension.class)
@NoArgsConstructor
public final class ContainerCopy implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        return goal
                .source()
                .filter(source -> !source.isNullable() && !isPassedOn(source, target, ctx))
                .filter(source -> isCopyable(source, target, ctx))
                .stream()
                .flatMap(source -> copyCode(target.getType(), source, target, ctx)
                        .or(() -> copyCode(source.getType(), source, target, ctx))
                        .stream()
                        .map(copy ->
                                Rule.of(COPY, "copy", NOOP, inputs -> copy.apply(inputs.single()), source(target))));
    }

    @VisibleForTesting
    boolean isCopyable(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return ctx.isAssignable(source, target)
                && (!ctx.isArray(target.getType()) || ctx.isSameType(source.getType(), target.getType()));
    }
}
