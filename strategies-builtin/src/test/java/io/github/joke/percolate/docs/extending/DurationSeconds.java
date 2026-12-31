package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionStep;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.stream.Stream;
import javax.lang.model.type.TypeKind;

// tag::conversion[]
// Gives the seconds of a Duration for a long.
public final class DurationSeconds implements Conversion {

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        if (goal.target().getType().getKind() != TypeKind.LONG) {
            return Stream.empty();
        }
        final var duration = ctx.typeNamed("java.time.Duration").orElseThrow();
        return Stream.of(
                ConversionStep.from(duration, "getSeconds", code -> CodeBlock.of("$L.getSeconds()", code.value())));
    }
}
// end::conversion[]
