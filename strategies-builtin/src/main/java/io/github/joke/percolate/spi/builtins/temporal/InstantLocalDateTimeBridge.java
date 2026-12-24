package io.github.joke.percolate.spi.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static java.util.stream.Collectors.toUnmodifiableSet;

// The single hop between the two temporal hubs (design D1/D3/D4 of change add-temporal-type-mapping): Instant ⇄
// LocalDateTime. Unlike every spoke conversion, this strategy implements ExpansionStrategy directly because it reads
// the demand's Directive for the zone (MappingZone) and stamps "zone" consumed on the OperationSpec it emits — the
// consumption-tracked option rail's contract (a strategy stamps only the keys it actually read). A zone declared on a
// binding whose winning plan never uses it (an absolute-only or local-only path) is therefore never stamped, and the
// directive-options rail reports it as having no effect.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class InstantLocalDateTimeBridge implements ExpansionStrategy {

    private static final String INSTANT = "java.time.Instant";
    private static final String LOCAL_DATE_TIME = "java.time.LocalDateTime";
    private static final String VALUE_ROLE = "value";

    private final MappingZone mappingZone = new MappingZone();

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var target = demand.target().withNullness(NON_NULL);
        if (ctx.isType(target.getType(), LOCAL_DATE_TIME)) {
            return toLocalDateTimeSpec(demand, target, ctx).map(Offer::of).stream();
        }
        if (ctx.isType(target.getType(), INSTANT)) {
            return toInstantSpec(demand, target, ctx).map(Offer::of).stream();
        }
        return Stream.empty();
    }

    // Instant -> LocalDateTime via instant.atZone(zone).toLocalDateTime().
    @VisibleForTesting
    Optional<OperationSpec> toLocalDateTimeSpec(
            final ProduceDemand demand, final TypeUse target, final ResolveCtx ctx) {
        final var instantElement = ctx.typeElementNamed(INSTANT);
        final var localDateTimeElement = ctx.typeElementNamed(LOCAL_DATE_TIME);
        if (instantElement == null || localDateTimeElement == null) {
            return Optional.empty();
        }
        final var instantType = instantElement.asType();
        final var localDateTimeType = localDateTimeElement.asType();
        final var zoneInput = mappingZone.declared(demand);
        final var zoneExpr = mappingZone.expression(zoneInput, ctx);
        final OperationCodegen codegen =
                inputs -> CodeBlock.of("$L.atZone($L).toLocalDateTime()", inputs.single(), zoneExpr);
        final var port = new Port(VALUE_ROLE, nonNull(instantType));
        return Optional.of(
                OperationSpec.of(conversion(instantType, localDateTimeType), codegen, STEP, List.of(port), target)
                        .withConsumed(zoneInput.stream().collect(toUnmodifiableSet())));
    }

    // LocalDateTime -> Instant via localDateTime.atZone(zone).toInstant().
    @VisibleForTesting
    Optional<OperationSpec> toInstantSpec(final ProduceDemand demand, final TypeUse target, final ResolveCtx ctx) {
        final var instantElement = ctx.typeElementNamed(INSTANT);
        final var localDateTimeElement = ctx.typeElementNamed(LOCAL_DATE_TIME);
        if (instantElement == null || localDateTimeElement == null) {
            return Optional.empty();
        }
        final var instantType = instantElement.asType();
        final var localDateTimeType = localDateTimeElement.asType();
        final var zoneInput = mappingZone.declared(demand);
        final var zoneExpr = mappingZone.expression(zoneInput, ctx);
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L.atZone($L).toInstant()", inputs.single(), zoneExpr);
        final var port = new Port(VALUE_ROLE, nonNull(localDateTimeType));
        return Optional.of(
                OperationSpec.of(conversion(localDateTimeType, instantType), codegen, STEP, List.of(port), target)
                        .withConsumed(zoneInput.stream().collect(toUnmodifiableSet())));
    }
}
