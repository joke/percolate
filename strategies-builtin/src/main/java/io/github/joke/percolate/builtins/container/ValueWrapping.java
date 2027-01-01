package io.github.joke.percolate.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.WRAP;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;

// Puts one value into a target container: the value is converted to the element of the target and then wrapped.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ValueWrapping implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        return ctx.containerOf(goal.target().withNullness(NON_NULL)).stream()
                .map(target -> target.isSequence() ? intoSequence(target, ctx) : intoPresence(target));
    }

    @VisibleForTesting
    Rule intoSequence(final ContainerView target, final ResolveCtx ctx) {
        final var sequence = (Sequence) target.getContainer();
        final var element = sequence.acceptsNullElements()
                ? target.element()
                : target.element().withNullness(NON_NULL);
        return Rule.of(WRAP, "wrap", STEP, sequence.wrap(target.getType(), ctx), Premise.from(element));
    }

    @VisibleForTesting
    Rule intoPresence(final ContainerView target) {
        final var presence = (Presence) target.getContainer();
        return Rule.of(
                WRAP,
                "wrap",
                STEP,
                presence.wrap(),
                Premise.from(target.element().withNullness(presence.acceptsNull() ? NULLABLE : NON_NULL)));
    }
}
