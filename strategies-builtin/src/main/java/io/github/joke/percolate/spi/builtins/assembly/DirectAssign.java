package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.USE;
import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.copyCode;

// Uses the source of a goal as the target, if Java accepts it there. It costs nothing. Its premise is the source
// itself: a value is never created only to use it.
//
// It gives no rule if the source or the target is a container that percolate copies, so such a value is never passed
// on (design D5 of change element-nullness).
//
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class DirectAssign implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        return goal.source().filter(source -> isUsable(source, target, ctx)).stream()
                .map(source ->
                        Rule.of(USE, "assign", NOOP, inputs -> CodeBlock.of("$L", inputs.single()), source(target)));
    }

    @VisibleForTesting
    boolean isUsable(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return ctx.isAssignable(source, target)
                && copyCode(target.getType(), target, ctx).isEmpty()
                && copyCode(source.getType(), target, ctx).isEmpty();
    }
}
