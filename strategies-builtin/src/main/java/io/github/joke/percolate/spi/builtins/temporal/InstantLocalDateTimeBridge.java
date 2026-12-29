package io.github.joke.percolate.spi.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionStep;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.Labels.conversion;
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
        if (ctx.isType(target.getType(), LOCAL_DATE_TIME)) {
            return toLocalDateTimeSpec(goal, target, ctx).stream();
        }
        if (ctx.isType(target.getType(), INSTANT)) {
            return toInstantSpec(goal, target, ctx).stream();
        }
        return Stream.empty();
    }

    // Instant -> LocalDateTime via instant.atZone(zone).toLocalDateTime().
    @VisibleForTesting
    Optional<ConversionStep> toLocalDateTimeSpec(final Goal goal, final TypeUse target, final ResolveCtx ctx) {
        final var instantElement = ctx.typeElementNamed(INSTANT);
        final var localDateTimeElement = ctx.typeElementNamed(LOCAL_DATE_TIME);
        if (instantElement == null || localDateTimeElement == null) {
            return Optional.empty();
        }
        final var instantType = instantElement.asType();
        final var localDateTimeType = localDateTimeElement.asType();
        final var zoneInput = mappingZone.declared(goal);
        final var zoneExpr = mappingZone.expression(zoneInput, ctx);
        final OperationCodegen codegen =
                inputs -> CodeBlock.of("$L.atZone($L).toLocalDateTime()", inputs.single(), zoneExpr);
        return Optional.of(ConversionStep.from(instantType, conversion(instantType, localDateTimeType), codegen)
                .consuming(zoneInput.stream().collect(toUnmodifiableSet())));
    }

    // LocalDateTime -> Instant via localDateTime.atZone(zone).toInstant().
    @VisibleForTesting
    Optional<ConversionStep> toInstantSpec(final Goal goal, final TypeUse target, final ResolveCtx ctx) {
        final var instantElement = ctx.typeElementNamed(INSTANT);
        final var localDateTimeElement = ctx.typeElementNamed(LOCAL_DATE_TIME);
        if (instantElement == null || localDateTimeElement == null) {
            return Optional.empty();
        }
        final var instantType = instantElement.asType();
        final var localDateTimeType = localDateTimeElement.asType();
        final var zoneInput = mappingZone.declared(goal);
        final var zoneExpr = mappingZone.expression(zoneInput, ctx);
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L.atZone($L).toInstant()", inputs.single(), zoneExpr);
        return Optional.of(ConversionStep.from(localDateTimeType, conversion(localDateTimeType, instantType), codegen)
                .consuming(zoneInput.stream().collect(toUnmodifiableSet())));
    }
}
