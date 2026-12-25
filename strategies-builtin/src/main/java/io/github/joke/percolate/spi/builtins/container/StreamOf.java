package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.Widening;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static io.github.joke.percolate.spi.Widening.hidesElements;

// Makes a Stream<E> of one value in one step, as handwritten code does: Stream.of(x), or Stream.ofNullable(x) if the
// declared source is nullable. A route through a List or a Set of one element needs two steps, so it never wins.
//
// Only a nullable source can give an empty stream. If a conversion result alone could do that, an element mapping with
// flatMap would leave out elements without an error. Stream.ofNullable weighs slightly more, so Stream.of wins if a
// conversion accepts null. Both weigh more for nullable elements, so a value that is null gives null instead of a
// container with one null element if the target permits both. Stream.ofNullable is the only form for an array, because
// Stream.of(array) makes a stream of its elements.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class StreamOf implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target();
        if (!ctx.isStream(to.getType()) || hidesElements(goal, to.argument(0), ctx)) {
            return Stream.empty();
        }
        return ofValue(goal, to.argument(0), ctx);
    }

    @VisibleForTesting
    Stream<Rule> ofValue(final Goal goal, final TypeUse element, final ResolveCtx ctx) {
        final var sourceNullness = valueNullness(goal);
        final var weight = weight(element) + Widening.weight(goal, element, ctx);
        final var ofNullable = singleton("ofNullable", weight + TIE_BREAK, element.withNullness(sourceNullness));
        if (ctx.isArray(element.getType())) {
            return Stream.of(ofNullable);
        }
        final var of = singleton("of", weight, element);
        return sourceNullness == NULLABLE ? Stream.of(of, ofNullable) : Stream.of(of);
    }

    @VisibleForTesting
    int weight(final TypeUse element) {
        return element.isNullable() ? CONTAINER + TIE_BREAK : CONTAINER;
    }

    // The value can be null only if the declared source can. An element that is null never becomes an empty stream, see
    // design D7 of change element-nullness: flatMap would leave it out, or a list would change its nesting without an
    // error.
    @VisibleForTesting
    Nullability valueNullness(final Goal goal) {
        return goal.source()
                .filter(source -> !goal.isElement())
                .map(TypeUse::getNullness)
                .orElse(NON_NULL);
    }

    @VisibleForTesting
    Rule singleton(final String factory, final int weight, final TypeUse element) {
        return Rule.of(
                "Stream." + factory,
                weight,
                inputs -> CodeBlock.of("$T.$N($L)", Stream.class, factory, inputs.single()),
                Premise.from(element));
    }
}
