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
        final var target = goal.target();
        final var cents = ctx.typeNamed("m.Cents");
        if (!ctx.isType(target, "m.Money") || cents.isEmpty()) {
            return Stream.empty();
        }
        return Stream.of(ConversionStep.from(
                cents.orElseThrow(),
                "cents",
                code -> CodeBlock.of("new $T($L.value)", target.getType(), code.value())));
    }
}
