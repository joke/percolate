package io.github.joke.percolate.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.Labels.conversion;
import static java.util.stream.Stream.concat;

// The absolute (instant-based) temporal family's single-hop spoke conversions to and from the Instant hub
// (design D1 of change add-temporal-type-mapping): java.util.Date, java.sql.Timestamp, OffsetDateTime, and
// ZonedDateTime. Every hop is target-driven and directive-blind — none reads a zone — because a spoke↔hub hop
// within one family never needs one (D1): OffsetDateTime/ZonedDateTime fix their zone/offset at the literal UTC
// in either direction, which never truncates the instant (the point in time is identical; only its zone-free
// textual representation changes) and never depends on the build machine's zone. The engine composes any cross-
// spoke pair (e.g. OffsetDateTime → Date) through Instant for free; a cross-family pair additionally crosses
// the zone bridge (InstantLocalDateTimeBridge).
//
// A java.sql.Date and a java.sql.Time are a java.util.Date, but their toInstant() throws, so no step from a Date takes
// them (see LocalTemporalConversion). A Timestamp is read by the toInstant() that it inherits and overrides.
@AutoService(Extension.class)
@NoArgsConstructor
public final class AbsoluteTemporalConversion implements Conversion {

    private static final String INSTANT = "java.time.Instant";
    private static final String DATE = "java.util.Date";
    private static final String TIMESTAMP = "java.sql.Timestamp";
    private static final String OFFSET_DATE_TIME = "java.time.OffsetDateTime";
    private static final String ZONED_DATE_TIME = "java.time.ZonedDateTime";
    private static final ClassName ZONE_OFFSET = ClassName.get("java.time", "ZoneOffset");

    // The spokes that have a from(Instant) factory. A Timestamp needs no step to the Instant: it is a Date.
    private static final List<String> METHOD_SPOKES = List.of(DATE, TIMESTAMP);
    private static final List<String> SQL_WITHOUT_INSTANT = List.of("java.sql.Date", "java.sql.Time");
    private static final List<String> FIXED_OFFSET_SPOKES = List.of(OFFSET_DATE_TIME, ZONED_DATE_TIME);

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        return steps(target, ctx).filter(step -> !isWithoutInstant(goal, target, ctx));
    }

    // Whether the step would ask a source for its instant that has none.
    @VisibleForTesting
    boolean isWithoutInstant(final Goal goal, final TypeUse target, final ResolveCtx ctx) {
        return goal.source()
                        .filter(source ->
                                SQL_WITHOUT_INSTANT.stream().anyMatch(fqn -> ctx.isAssignableToNamed(source, fqn)))
                        .isPresent()
                && ctx.isType(target, INSTANT);
    }

    @VisibleForTesting
    Stream<ConversionStep> steps(final TypeUse target, final ResolveCtx ctx) {
        if (ctx.isType(target, INSTANT)) {
            return toInstantSteps(ctx);
        }
        return fromInstantStep(target, ctx).stream();
    }

    @VisibleForTesting
    Stream<ConversionStep> toInstantSteps(final ResolveCtx ctx) {
        return concat(
                toInstantByMethod(DATE, ctx).stream(),
                FIXED_OFFSET_SPOKES.stream()
                        .map(fqn -> toInstantByMethod(fqn, ctx))
                        .flatMap(Optional::stream));
    }

    @VisibleForTesting
    Optional<ConversionStep> toInstantByMethod(final String spokeFqn, final ResolveCtx ctx) {
        return ctx.typeNamed(spokeFqn).flatMap(spoke -> ctx.typeNamed(INSTANT)
                .map(instant -> step(spoke, instant, code -> CodeBlock.of("$L.toInstant()", code.value()))));
    }

    @VisibleForTesting
    Optional<ConversionStep> fromInstantStep(final TypeUse target, final ResolveCtx ctx) {
        if (isMethodSpoke(target, ctx)) {
            return fromInstantByFactory(target, ctx);
        }
        return fixedOffsetMethodName(target, ctx).flatMap(method -> fromInstantAtFixedOffset(target, ctx, method));
    }

    @VisibleForTesting
    boolean isMethodSpoke(final TypeUse target, final ResolveCtx ctx) {
        return METHOD_SPOKES.stream().anyMatch(fqn -> ctx.isType(target, fqn));
    }

    // The Instant accessor method name for a fixed-offset spoke target, or empty when target is neither.
    @VisibleForTesting
    Optional<String> fixedOffsetMethodName(final TypeUse target, final ResolveCtx ctx) {
        if (ctx.isType(target, OFFSET_DATE_TIME)) {
            return Optional.of("atOffset");
        }
        if (ctx.isType(target, ZONED_DATE_TIME)) {
            return Optional.of("atZone");
        }
        return Optional.empty();
    }

    @VisibleForTesting
    Optional<ConversionStep> fromInstantByFactory(final TypeUse target, final ResolveCtx ctx) {
        return ctx.typeNamed(INSTANT)
                .map(instant ->
                        step(instant, target, code -> CodeBlock.of("$T.from($L)", target.getType(), code.value())));
    }

    @VisibleForTesting
    Optional<ConversionStep> fromInstantAtFixedOffset(final TypeUse target, final ResolveCtx ctx, final String method) {
        return ctx.typeNamed(INSTANT)
                .map(instant -> step(
                        instant, target, code -> CodeBlock.of("$L.$N($T.UTC)", code.value(), method, ZONE_OFFSET)));
    }

    @VisibleForTesting
    ConversionStep step(final TypeUse from, final TypeUse to, final Codegen codegen) {
        return ConversionStep.from(from, conversion(from, to), codegen);
    }
}
