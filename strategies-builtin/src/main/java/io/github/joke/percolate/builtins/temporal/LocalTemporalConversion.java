package io.github.joke.percolate.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.Labels.conversion;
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
        return steps(goal.target(), ctx);
    }

    @VisibleForTesting
    Stream<ConversionStep> steps(final TypeUse target, final ResolveCtx ctx) {
        if (ctx.isType(target, LOCAL_DATE_TIME)) {
            return methodStep(LOCAL_DATE, LOCAL_DATE_TIME, "atStartOfDay", ctx).stream();
        }
        if (ctx.isType(target, LOCAL_DATE)) {
            return concat(
                    methodStep(LOCAL_DATE_TIME, LOCAL_DATE, "toLocalDate", ctx).stream(),
                    methodStep(SQL_DATE, LOCAL_DATE, "toLocalDate", ctx).stream());
        }
        if (ctx.isType(target, LOCAL_TIME)) {
            return methodStep(SQL_TIME, LOCAL_TIME, "toLocalTime", ctx).stream();
        }
        return Stream.empty();
    }

    @VisibleForTesting
    Optional<ConversionStep> methodStep(
            final String source, final String target, final String method, final ResolveCtx ctx) {
        return ctx.typeNamed(source).flatMap(from -> ctx.typeNamed(target).map(to -> step(from, to, method)));
    }

    @VisibleForTesting
    ConversionStep step(final TypeUse from, final TypeUse to, final String method) {
        return ConversionStep.from(from, conversion(from, to), code -> CodeBlock.of("$L.$N()", code.value(), method));
    }
}
