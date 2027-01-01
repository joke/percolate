package io.github.joke.percolate.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.container.ContainerCopies.copyCode;
import static io.github.joke.percolate.builtins.container.ContainerCopies.isPassedOn;
import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.USE;

// Uses the source of a goal as the target, if Java accepts it there. It costs nothing. Its premise is the source
// itself: a value is never created only to use it.
//
// It gives no rule if the source or the target is a container that percolate copies, so such a value is never passed
// on (design D5 of change element-nullness). The one exception is a value that never changes, for a target of the same
// type that is marked as unmodifiable (ContainerCopies).
//
@AutoService(Extension.class)
@NoArgsConstructor
public final class DirectAssign implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        return goal.source().filter(source -> isUsable(source, target, ctx)).stream()
                .map(source -> Rule.of(USE, "assign", NOOP, code -> CodeBlock.of("$L", code.value()), source(target)));
    }

    // PresentValue asks this too: whether the body for a value is the value itself.
    public boolean isUsable(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return ctx.isAssignable(source, target) && (isPassedOn(source, target, ctx) || !isCopied(source, target, ctx));
    }

    @VisibleForTesting
    boolean isCopied(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        return copyCode(target, source, target, ctx).isPresent()
                || copyCode(source, source, target, ctx).isPresent();
    }
}
