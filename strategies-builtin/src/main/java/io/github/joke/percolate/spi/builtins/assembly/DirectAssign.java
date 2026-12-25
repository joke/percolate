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

// Identity assignment as a unary OperationSpec (design D1), target-driven: for any demand it offers an identity that
// produces the target from a source that fits, so the value flows through unchanged. It costs nothing for a source of
// the same type. The use of a source as its supertype is one built-in step, so a method of the author that converts the
// subtype wins. Its single port is reuse-only (byTypeOrDecline): the driver binds an in-scope source that fits, or the
// operation does not apply. It never mints one. (You do not manufacture a value just to copy it to itself; a produced
// value of the same type already feeds the target directly.) It reads no candidate.
//
// It makes no offer for a container that percolate copies: the source itself never becomes such a target (design D5 of
// change element-nullness). For the same reason, it does not use a container as an Object.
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
