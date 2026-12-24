package io.github.joke.percolate.spi.builtins.temporal;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.MemberRequest;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.MemberRequest.field;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;

// @Map(format = "…") for String ⇄ java.time types (design D6 of change add-temporal-type-mapping): parses a
// String source into, and renders a String from, LocalDate, LocalDateTime, OffsetDateTime, or ZonedDateTime,
// via a java.time.format.DateTimeFormatter — immutable and thread-safe, so it is requested as a single shared
// private static final class member (deduplicated by pattern) rather than rebuilt per call. Implements
// ExpansionStrategy directly (like InstantLocalDateTimeBridge) because it reads the directive and stamps
// "format" consumed. Formatting is target-blind in one direction (any roster java.time type in scope may format
// to String, over-emitted so the engine picks whichever is reachable) and source-blind in the other (String
// always parses to the demanded java.time target).
//
// An Instant has no wall-clock reading, so its formatter gets a zone (MappingZone). This direct step wins over each
// route through a different type and loses nothing: an offset in the pattern is written, and an offset in the text is
// used.
//
// The author declares the format and thus accepts that a wrong text throws. A parse is a normal conversion and not a
// partial operation, so an unrelated method never wins because of that (design D12 of change element-nullness).
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class TemporalFormat implements ExpansionStrategy {

    private static final ClassName DATE_TIME_FORMATTER = ClassName.get("java.time.format", "DateTimeFormatter");
    private static final String STRING = "java.lang.String";
    private static final List<String> JAVA_TIME_ROSTER = List.of(
            "java.time.LocalDate", "java.time.LocalDateTime", "java.time.OffsetDateTime", "java.time.ZonedDateTime");
    private static final ClassName INSTANT = ClassName.get("java.time", "Instant");
    private static final String VALUE_ROLE = "value";
    private static final String FORMAT_KEY = "format";
    private static final String DEDUP_PREFIX = "temporal-format:";

    private final MappingZone mappingZone = new MappingZone();

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var formatInput = demand.directive().flatMap(directive -> directive.input(FORMAT_KEY));
        final var pattern = formatInput.flatMap(DirectiveInput::getValue);
        if (pattern.isEmpty()) {
            return Stream.empty();
        }
        final var target = demand.target().withNullness(NON_NULL);
        final var memberRequest = formatterRequest(pattern.get());
        final var input = formatInput.orElseThrow();
        if (ctx.isType(target.getType(), STRING)) {
            final var fromRoster = JAVA_TIME_ROSTER.stream()
                    .map(fqn -> formatStep(fqn, target, memberRequest, input, ctx))
                    .flatMap(Optional::stream);
            return concat(fromRoster, formatInstantStep(demand, memberRequest, input, ctx).stream())
                    .map(Offer::of);
        }
        final var parse = ctx.isType(target.getType(), INSTANT.canonicalName())
                ? parseInstantStep(demand, memberRequest, input, ctx)
                : parseStep(target, memberRequest, input, ctx);
        return parse.map(Offer::of).stream();
    }

    @VisibleForTesting
    MemberRequest formatterRequest(final String pattern) {
        return field(
                DATE_TIME_FORMATTER,
                CodeBlock.of("$T.ofPattern($S)", DATE_TIME_FORMATTER, pattern),
                DEDUP_PREFIX + pattern);
    }

    // sourceFqn.format(formatter) — one over-emitted candidate per roster java.time source type.
    @VisibleForTesting
    Optional<OperationSpec> formatStep(
            final String sourceFqn,
            final TypeUse target,
            final MemberRequest memberRequest,
            final DirectiveInput formatInput,
            final ResolveCtx ctx) {
        final var sourceElement = ctx.typeElementNamed(sourceFqn);
        if (sourceElement == null) {
            return Optional.empty();
        }
        final var sourceType = sourceElement.asType();
        final OperationCodegen codegen =
                inputs -> CodeBlock.of("$L.format($L)", inputs.single(), inputs.member(memberRequest.getDedupKey()));
        final var port = new Port(VALUE_ROLE, nonNull(sourceType));
        return Optional.of(
                OperationSpec.of(conversion(sourceType, target.getType()), codegen, STEP, List.of(port), target)
                        .withConsumed(Set.of(formatInput))
                        .withMemberRequests(List.of(memberRequest)));
    }

    // Target.parse(str, formatter) — the demanded java.time target, parsed from a String.
    @VisibleForTesting
    Optional<OperationSpec> parseStep(
            final TypeUse target,
            final MemberRequest memberRequest,
            final DirectiveInput formatInput,
            final ResolveCtx ctx) {
        final var isRosterTarget = JAVA_TIME_ROSTER.stream().anyMatch(fqn -> ctx.isType(target.getType(), fqn));
        if (!isRosterTarget) {
            return Optional.empty();
        }
        final var stringElement = ctx.typeElementNamed(STRING);
        if (stringElement == null) {
            return Optional.empty();
        }
        final var stringType = stringElement.asType();
        final OperationCodegen codegen = inputs -> CodeBlock.of(
                "$T.parse($L, $L)", target.getType(), inputs.single(), inputs.member(memberRequest.getDedupKey()));
        final var port = new Port(VALUE_ROLE, nonNull(stringType));
        return Optional.of(
                OperationSpec.of(conversion(stringType, target.getType()), codegen, STEP, List.of(port), target)
                        .withConsumed(Set.of(formatInput))
                        .withMemberRequests(List.of(memberRequest)));
    }

    // formatter.withZone(zone).format(instant).
    @VisibleForTesting
    Optional<OperationSpec> formatInstantStep(
            final ProduceDemand demand,
            final MemberRequest memberRequest,
            final DirectiveInput formatInput,
            final ResolveCtx ctx) {
        final var instantElement = ctx.typeElementNamed(INSTANT.canonicalName());
        if (instantElement == null) {
            return Optional.empty();
        }
        final var zoneInput = mappingZone.declared(demand);
        final var zone = mappingZone.expression(zoneInput, ctx);
        final OperationCodegen codegen = inputs -> CodeBlock.of(
                "$L$Z.withZone($L)$Z.format($L)", inputs.member(memberRequest.getDedupKey()), zone, inputs.single());
        final var instantType = instantElement.asType();
        final var target = demand.target().withNullness(NON_NULL);
        final var port = new Port(VALUE_ROLE, nonNull(instantType));
        return Optional.of(
                OperationSpec.of(conversion(instantType, target.getType()), codegen, STEP, List.of(port), target)
                        .withConsumed(consumed(formatInput, zoneInput))
                        .withMemberRequests(List.of(memberRequest)));
    }

    // formatter.withZone(zone).parse(str, Instant::from); the zone applies only if the text has no offset.
    @VisibleForTesting
    Optional<OperationSpec> parseInstantStep(
            final ProduceDemand demand,
            final MemberRequest memberRequest,
            final DirectiveInput formatInput,
            final ResolveCtx ctx) {
        final var stringElement = ctx.typeElementNamed(STRING);
        if (stringElement == null) {
            return Optional.empty();
        }
        final var zoneInput = mappingZone.declared(demand);
        final var zone = mappingZone.expression(zoneInput, ctx);
        final OperationCodegen codegen = inputs -> CodeBlock.of(
                "$L$Z.withZone($L)$Z.parse($L, $T::from)",
                inputs.member(memberRequest.getDedupKey()),
                zone,
                inputs.single(),
                INSTANT);
        final var stringType = stringElement.asType();
        final var target = demand.target().withNullness(NON_NULL);
        final var port = new Port(VALUE_ROLE, nonNull(stringType));
        return Optional.of(
                OperationSpec.of(conversion(stringType, target.getType()), codegen, STEP, List.of(port), target)
                        .withConsumed(consumed(formatInput, zoneInput))
                        .withMemberRequests(List.of(memberRequest)));
    }

    @VisibleForTesting
    Set<DirectiveInput> consumed(final DirectiveInput formatInput, final Optional<DirectiveInput> zoneInput) {
        return concat(Stream.of(formatInput), zoneInput.stream()).collect(toUnmodifiableSet());
    }
}
