package io.github.joke.percolate.spi.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionStep;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static java.util.stream.Stream.concat;

// The local (wall-time, no instant) temporal family's single-hop spoke conversion to and from the LocalDateTime
// hub (design D1/D2 of change add-temporal-type-mapping): LocalDate. Neither hop reads a zone — the local
// family never crosses a zone boundary on its own. LocalDate → LocalDateTime uses atStartOfDay() (the one place
// 00:00:00 legitimately appears: the source inherently never had a time — D2's no-truncation invariant).
// LocalDateTime → LocalDate uses toLocalDate(), an explicit user-requested narrowing to a date-only target, not
// a hub silently dropping time. The SQL types have no instant, so their toInstant() throws: a java.sql.Date is read as
// its LocalDate, and a java.sql.Time as its LocalTime. A compilation without the module java.sql has neither type, and
// then neither step exists.
@AutoService(Extension.class)
@NoArgsConstructor
public final class LocalTemporalConversion implements Conversion {

    private static final String LOCAL_DATE = "java.time.LocalDate";
    private static final String LOCAL_DATE_TIME = "java.time.LocalDateTime";
    private static final String LOCAL_TIME = "java.time.LocalTime";
    private static final String SQL_DATE = "java.sql.Date";
    private static final String SQL_TIME = "java.sql.Time";

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        return steps(goal.target().getType(), ctx);
    }

    @VisibleForTesting
    Stream<ConversionStep> steps(final TypeMirror target, final ResolveCtx ctx) {
        if (ctx.isType(target, LOCAL_DATE_TIME)) {
            return atStartOfDayStep(ctx).stream();
        }
        if (ctx.isType(target, LOCAL_DATE)) {
            return concat(toLocalDateStep(ctx).stream(), sqlStep(SQL_DATE, LOCAL_DATE, "toLocalDate", ctx).stream());
        }
        if (ctx.isType(target, LOCAL_TIME)) {
            return sqlStep(SQL_TIME, LOCAL_TIME, "toLocalTime", ctx).stream();
        }
        return Stream.empty();
    }

    // An SQL type to the java.time type that it stands for, via its own method.
    @VisibleForTesting
    Optional<ConversionStep> sqlStep(
            final String source, final String target, final String method, final ResolveCtx ctx) {
        final var sourceElement = ctx.typeElementNamed(source);
        final var targetElement = ctx.typeElementNamed(target);
        if (sourceElement == null || targetElement == null) {
            return Optional.empty();
        }
        final var sourceType = sourceElement.asType();
        final var targetType = targetElement.asType();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L.$N()", inputs.single(), method);
        return Optional.of(ConversionStep.from(sourceType, conversion(sourceType, targetType), codegen));
    }

    // LocalDate → LocalDateTime via atStartOfDay() — the source inherently carries no time.
    @VisibleForTesting
    Optional<ConversionStep> atStartOfDayStep(final ResolveCtx ctx) {
        final var localDateElement = ctx.typeElementNamed(LOCAL_DATE);
        final var localDateTimeElement = ctx.typeElementNamed(LOCAL_DATE_TIME);
        if (localDateElement == null || localDateTimeElement == null) {
            return Optional.empty();
        }
        final var localDateType = localDateElement.asType();
        final var localDateTimeType = localDateTimeElement.asType();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L.atStartOfDay()", inputs.single());
        return Optional.of(ConversionStep.from(localDateType, conversion(localDateType, localDateTimeType), codegen));
    }

    // LocalDateTime → LocalDate via toLocalDate() — a user-requested narrowing, not a hub truncation.
    @VisibleForTesting
    Optional<ConversionStep> toLocalDateStep(final ResolveCtx ctx) {
        final var localDateElement = ctx.typeElementNamed(LOCAL_DATE);
        final var localDateTimeElement = ctx.typeElementNamed(LOCAL_DATE_TIME);
        if (localDateElement == null || localDateTimeElement == null) {
            return Optional.empty();
        }
        final var localDateType = localDateElement.asType();
        final var localDateTimeType = localDateTimeElement.asType();
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L.toLocalDate()", inputs.single());
        return Optional.of(
                ConversionStep.from(localDateTimeType, conversion(localDateTimeType, localDateType), codegen));
    }
}
