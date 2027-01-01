package io.github.joke.percolate.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.Labels.conversion;
import static java.util.stream.Collectors.toUnmodifiableSet;

// The step between the two temporal types in the middle: Instant and LocalDateTime (design D1/D3/D4 of change
// add-temporal-type-mapping). It reads the option zone of the goal (MappingZone) and states that the rule used it. A
// zone
// that is declared on a mapping whose selected rules do not use it is therefore reported as without effect.
@AutoService(Extension.class)
@NoArgsConstructor
public final class InstantLocalDateTimeBridge implements Conversion {

    private static final String INSTANT = "java.time.Instant";
    private static final String LOCAL_DATE_TIME = "java.time.LocalDateTime";

    private final MappingZone mappingZone = new MappingZone();

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (ctx.isType(target, LOCAL_DATE_TIME)) {
            return crossing(goal, INSTANT, LOCAL_DATE_TIME, "toLocalDateTime", ctx).stream();
        }
        if (ctx.isType(target, INSTANT)) {
            return crossing(goal, LOCAL_DATE_TIME, INSTANT, "toInstant", ctx).stream();
        }
        return Stream.empty();
    }

    // One side becomes the other one via value.atZone(zone).<method>().
    @VisibleForTesting
    Optional<ConversionStep> crossing(
            final Goal goal, final String source, final String target, final String method, final ResolveCtx ctx) {
        return ctx.typeNamed(source)
                .flatMap(from -> ctx.typeNamed(target).map(to -> step(goal, from, to, method, ctx)));
    }

    @VisibleForTesting
    ConversionStep step(
            final Goal goal, final TypeUse from, final TypeUse to, final String method, final ResolveCtx ctx) {
        final var zoneInput = mappingZone.declared(goal);
        final var zoneExpr = mappingZone.expression(zoneInput, ctx);
        final Codegen codegen = code -> CodeBlock.of("$L.atZone($L).$N()", code.value(), zoneExpr, method);
        return ConversionStep.from(from, conversion(from, to), codegen)
                .consuming(zoneInput.stream().collect(toUnmodifiableSet()));
    }
}
