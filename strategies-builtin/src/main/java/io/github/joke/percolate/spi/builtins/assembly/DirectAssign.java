package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Widening.hidesContainer;
import static io.github.joke.percolate.spi.Widening.weight;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.copyCode;

// Uses the source of a goal as the target, if it fits. It costs nothing for a source of the same type. The use of a
// source
// as its supertype is one built-in step, so a method of the author that converts the subtype wins. Its premise is the
// source itself: a value is never created only to copy it.
//
// It gives no rule for a container that percolate copies: the source itself never becomes such a target (design D5 of
// change element-nullness). For the same reason it does not use a container as an Object.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class DirectAssign implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target();
        if (copyCode(to.getType(), ctx).isPresent() || hidesContainer(goal, to, ctx)) {
            return Stream.empty();
        }
        return Stream.of(
                Rule.of("assign", weight(goal, to, ctx), inputs -> CodeBlock.of("$L", inputs.single()), source(to)));
    }
}
