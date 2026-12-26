package io.github.joke.percolate.spi.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;

// @Map(format = "…") for String ⇄ java.util.Date/java.sql.Timestamp (design D6 of change add-temporal-type-
// mapping): unlike TemporalFormat, this uses a fresh, per-call new java.text.SimpleDateFormat(pattern) — it is
// not thread-safe, so it declares no member request (never shared, never hoisted). SimpleDateFormat.parse
// declares the checked ParseException; since a production is a single expression (no statement-level codegen),
// parsing is wrapped in an immediately-invoked cast lambda that rethrows it unchecked — the standard idiom for
// a checked call in expression position.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class LegacyTemporalFormat implements ExpansionStrategy {

    private static final ClassName SIMPLE_DATE_FORMAT = ClassName.get("java.text", "SimpleDateFormat");
    private static final ClassName PARSE_EXCEPTION = ClassName.get("java.text", "ParseException");
    private static final ClassName DATE = ClassName.get("java.util", "Date");
    private static final ClassName TIMESTAMP = ClassName.get("java.sql", "Timestamp");
    private static final ClassName SUPPLIER = ClassName.get("java.util.function", "Supplier");
    private static final ClassName RUNTIME_EXCEPTION = ClassName.get(RuntimeException.class);
    private static final String STRING = "java.lang.String";
    private static final String FORMAT_KEY = "format";

    private final TemporalValues values = new TemporalValues();

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var formatInput = goal.option(FORMAT_KEY);
        final var pattern = formatInput.flatMap(DirectiveInput::getValue);
        if (pattern.isEmpty()) {
            return Stream.empty();
        }
        final var target = goal.target();
        final var toText = ctx.isType(target.getType(), STRING);
        final var input = formatInput.orElseThrow();
        final var problem = values.dateFormatProblem(pattern.get());
        return problem.isPresent()
                ? refusal(target, toText, input, problem.get(), ctx)
                : formats(goal, pattern.get(), input, toText, ctx).map(Answer.class::cast);
    }

    // The reason belongs to a goal that a format could reach.
    @VisibleForTesting
    Stream<Answer> refusal(
            final TypeUse target,
            final boolean toText,
            final DirectiveInput input,
            final String problem,
            final ResolveCtx ctx) {
        return toText || legacyTargetKind(target, ctx).isPresent()
                ? Stream.of(Refusal.of(input.getSubject(), problem))
                : Stream.empty();
    }

    @VisibleForTesting
    Stream<Rule> formatting(
            final TypeUse target, final String pattern, final DirectiveInput input, final ResolveCtx ctx) {
        return Stream.of("java.util.Date", "java.sql.Timestamp")
                .map(fqn -> formatStep(fqn, target, pattern, input, ctx))
                .flatMap(Optional::stream);
    }

    // A java.time value is formatted by its own formatter (TemporalFormat), so it never takes the way through a Date to
    // this one.
    @VisibleForTesting
    Stream<Rule> formats(
            final Goal goal,
            final String pattern,
            final DirectiveInput input,
            final boolean toText,
            final ResolveCtx ctx) {
        final var target = goal.target();
        if (!toText) {
            return parseStep(target, pattern, input, ctx).stream();
        }
        return isJavaTime(goal, ctx) ? Stream.empty() : formatting(target, pattern, input, ctx);
    }

    @VisibleForTesting
    boolean isJavaTime(final Goal goal, final ResolveCtx ctx) {
        return goal.source()
                .filter(source -> ctx.qualifiedName(source.getType()).startsWith("java.time."))
                .isPresent();
    }

    // new SimpleDateFormat(pattern).format($L) — a fresh formatter per call, never shared.
    @VisibleForTesting
    Optional<Rule> formatStep(
            final String sourceFqn,
            final TypeUse target,
            final String pattern,
            final DirectiveInput formatInput,
            final ResolveCtx ctx) {
        final var sourceElement = ctx.typeElementNamed(sourceFqn);
        if (sourceElement == null) {
            return Optional.empty();
        }
        final var sourceType = sourceElement.asType();
        final OperationCodegen codegen =
                inputs -> CodeBlock.of("new $T($S).format($L)", SIMPLE_DATE_FORMAT, pattern, inputs.single());
        return Optional.of(Rule.of(
                        CONVERT,
                        conversion(sourceType, target.getType()),
                        STEP,
                        codegen,
                        Premise.from(nonNull(sourceType)))
                .withConsumed(Set.of(formatInput)));
    }

    // String -> Date/Timestamp via a fresh SimpleDateFormat, its checked ParseException rethrown.
    @VisibleForTesting
    Optional<Rule> parseStep(
            final TypeUse target, final String pattern, final DirectiveInput formatInput, final ResolveCtx ctx) {
        final var isTimestamp = legacyTargetKind(target, ctx);
        if (isTimestamp.isEmpty()) {
            return Optional.empty();
        }
        final var stringElement = ctx.typeElementNamed(STRING);
        if (stringElement == null) {
            return Optional.empty();
        }
        final var stringType = stringElement.asType();
        final var codegen = isTimestamp.get() ? timestampParseCodegen(pattern) : dateParseCodegen(pattern);
        return Optional.of(Rule.of(
                        CONVERT,
                        conversion(stringType, target.getType()),
                        STEP,
                        codegen,
                        Premise.from(nonNull(stringType)))
                .withConsumed(Set.of(formatInput)));
    }

    // Empty when target is neither legacy type; else true for Timestamp, false for Date.
    @VisibleForTesting
    Optional<Boolean> legacyTargetKind(final TypeUse target, final ResolveCtx ctx) {
        if (ctx.isType(target.getType(), "java.util.Date")) {
            return Optional.of(false);
        }
        if (ctx.isType(target.getType(), "java.sql.Timestamp")) {
            return Optional.of(true);
        }
        return Optional.empty();
    }

    @VisibleForTesting
    OperationCodegen dateParseCodegen(final String pattern) {
        return inputs -> parseAsDate(pattern, inputs.single());
    }

    @VisibleForTesting
    OperationCodegen timestampParseCodegen(final String pattern) {
        return inputs -> CodeBlock.of("new $T($L.getTime())", TIMESTAMP, parseAsDate(pattern, inputs.single()));
    }

    @VisibleForTesting
    CodeBlock parseAsDate(final String pattern, final CodeBlock source) {
        return CodeBlock.of(
                "(($T<$T>) () -> { try { return new $T($S).parse($L); } catch ($T e) { throw new $T(e); } }).get()",
                SUPPLIER,
                DATE,
                SIMPLE_DATE_FORMAT,
                pattern,
                source,
                PARSE_EXCEPTION,
                RUNTIME_EXCEPTION);
    }
}
