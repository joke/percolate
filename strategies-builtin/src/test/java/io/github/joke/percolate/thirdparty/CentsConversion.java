package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionStep;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.stream.Stream;

/** A conversion of a third party: it gives an {@code m.Money} for an {@code m.Cents}, and knows no method. */
public final class CentsConversion implements Conversion {

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().getType();
        final var cents = ctx.typeElementNamed("m.Cents");
        if (!ctx.isType(target, "m.Money") || cents == null) {
            return Stream.empty();
        }
        return Stream.of(ConversionStep.from(
                cents.asType(), "cents", code -> CodeBlock.of("new $T($L.value)", target, code.value())));
    }
}
