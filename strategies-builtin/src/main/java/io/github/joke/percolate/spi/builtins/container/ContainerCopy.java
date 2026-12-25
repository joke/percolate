package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Weights.COPY;
import static io.github.joke.percolate.spi.Widening.isWidened;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.copyCode;

// Copies a source container with the same content as the target, so that a later change of one of them does not change
// the other one. The elements are passed on. The premise accepts only a source that is not null, because the copy of
// null
// throws; the null-safe mapping puts the copy around a source that can be null.
//
// A copy weighs less than a stream with its two steps, and more than a call of a method. A method of the author with
// the same types thus replaces the copy.
//
// The clone of an Integer[] is an Integer[], and it throws if a Double is put into it. An array of a subtype thus gets
// no copy, and the element mapping makes a new Number[].
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ContainerCopy implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target().withNullness(NON_NULL);
        if (ctx.isArray(to.getType()) && isWidened(goal, to, ctx)) {
            return Stream.empty();
        }
        return copyCode(to.getType(), ctx)
                .map(copy -> Rule.of("copy", COPY, inputs -> copy.render(inputs.single()), Premise.source(to)))
                .stream();
    }
}
