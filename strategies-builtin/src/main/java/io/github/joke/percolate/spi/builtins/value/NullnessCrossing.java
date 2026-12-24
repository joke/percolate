package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.LiteralCoercion.coerce;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Offer.refusal;
import static io.github.joke.percolate.spi.Port.argument;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.NOOP;

// The default for a value that can be absent. It reads only the demand:
//
//   [coalesce] if the binding declares a defaultValue, over the argument of the target: requireNonNullElse for a
//   nullable value, and orElse for an Optional. The argument owns the declared source (design D4 of change
//   select-by-cost-only), so no route can ignore the default.
//
//   a refusal if a declared target that is not NULLABLE has a source that can be absent, and no default. Percolate
//   never generates a check that throws, so the author must decide (design D9 of change make-nullness-explicit).
//
// A default that is no literal of the target is refused.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class NullnessCrossing implements ExpansionStrategy {

    static final String DEFAULT_VALUE_KEY = "defaultValue";

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var target = demand.target().withNullness(NON_NULL);
        final var defaultInput = demand.directive().flatMap(directive -> directive.input(DEFAULT_VALUE_KEY));
        final var raw = defaultInput.flatMap(DirectiveInput::getValue);
        if (raw.isEmpty()) {
            return contradiction(demand, ctx).stream();
        }
        final var input = defaultInput.orElseThrow();
        final var coerced = coerce(raw.get(), target.getType());
        if (coerced.isEmpty()) {
            return Stream.of(refusal(
                    input.getSubject(), "cannot coerce '" + raw.get() + "' to " + ctx.simpleName(target.getType())));
        }
        return coalesce(target, coerced.get(), input, ctx).map(Offer::of);
    }

    // Why the source does not feed the declared target: it can be absent, or a type argument has a different nullness.
    @VisibleForTesting
    Optional<Offer> contradiction(final ProduceDemand demand, final ResolveCtx ctx) {
        return demand.source().flatMap(source -> demand.declaredTarget()
                .flatMap(target -> absence(demand, source, target, ctx)
                        .or(() -> differentParts(source, demand.target(), target, ctx)))
                .map(message -> refusal(none(), message)));
    }

    @VisibleForTesting
    Optional<String> absence(
            final ProduceDemand demand, final TypeUse source, final String target, final ResolveCtx ctx) {
        if (acceptsAbsence(demand.target(), ctx) || !source.canBeAbsent(ctx)) {
            return Optional.empty();
        }
        return Optional.of(message(target, source.isNullable(), demand.isElement()));
    }

    // An Optional and a Stream can be empty, so they accept each source.
    @VisibleForTesting
    boolean acceptsAbsence(final TypeUse target, final ResolveCtx ctx) {
        return target.isNullable() || ctx.isOptional(target.getType()) || ctx.isStream(target.getType());
    }

    // A raw type has no arguments, so there is nothing to compare.
    @VisibleForTesting
    boolean hasNoParts(final TypeUse source, final TypeUse demanded) {
        return source.getArguments().isEmpty() || demanded.getArguments().isEmpty();
    }

    // The types are equal for Java, and only the nullness of a type argument is different. It is reported if no
    // element mapping and no method solves the difference.
    @VisibleForTesting
    Optional<String> differentParts(
            final TypeUse source, final TypeUse demanded, final String target, final ResolveCtx ctx) {
        if (hasNoParts(source, demanded)
                || !ctx.isAssignable(source.getType(), demanded.getType())
                || ctx.fits(source.withNullness(demanded.getNullness()), demanded)) {
            return Optional.empty();
        }
        return Optional.of(
                "the source of " + target + " has the type " + source.text() + ", but the target has the type "
                        + demanded.text() + ". Declare the same nullness, or add a method that converts it");
    }

    @VisibleForTesting
    String message(final String target, final boolean isNullable, final boolean isElement) {
        return "the source of " + target + " can be " + (isNullable ? "null" : "empty") + ", but the target is not"
                + " @Nullable. Make the target @Nullable, " + defaultSolution(isElement) + "or add a method "
                + methodSolution(isNullable);
    }

    // A default belongs to a binding, so an element has none.
    @VisibleForTesting
    String defaultSolution(final boolean isElement) {
        return isElement ? "" : "declare a defaultValue in @Map, ";
    }

    @VisibleForTesting
    String methodSolution(final boolean isNullable) {
        return isNullable ? "that accepts null" : "with an Optional parameter";
    }

    // Both forms that can produce target: from a nullable value and from an Optional<T>.
    @VisibleForTesting
    Stream<OperationSpec> coalesce(
            final TypeUse target, final CodeBlock literal, final DirectiveInput defaultInput, final ResolveCtx ctx) {
        final var specs = Stream.<OperationSpec>builder();
        if (ctx.isDeclared(target.getType())) {
            specs.add(coalesceSpec(
                    argument(target.withNullness(NULLABLE)),
                    target,
                    inputs -> CodeBlock.of("$T.requireNonNullElse($L, $L)", Objects.class, inputs.single(), literal),
                    defaultInput));
        }
        optionalOf(target, ctx)
                .ifPresent(optional -> specs.add(coalesceSpec(
                        argument(optional),
                        target,
                        inputs -> CodeBlock.of("$L$Z.orElse($L)", inputs.single(), literal),
                        defaultInput)));
        return specs.build();
    }

    @VisibleForTesting
    OperationSpec coalesceSpec(
            final Port port, final TypeUse target, final OperationCodegen codegen, final DirectiveInput defaultInput) {
        return OperationSpec.of("coalesce", codegen, NOOP, List.of(port), target)
                .withConsumed(Set.of(defaultInput));
    }

    // Optional<element> for a reference element, or empty (no Optional of a primitive).
    @VisibleForTesting
    Optional<TypeUse> optionalOf(final TypeUse element, final ResolveCtx ctx) {
        if (!ctx.isReferenceType(element.getType())) {
            return Optional.empty();
        }
        final var optionalElement = ctx.typeElementNamed("java.util.Optional");
        if (optionalElement == null) {
            return Optional.empty();
        }
        return Optional.of(nonNull(ctx.declaredType(optionalElement, element.getType()), element));
    }
}
