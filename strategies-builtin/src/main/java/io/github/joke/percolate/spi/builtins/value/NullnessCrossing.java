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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.LiteralCoercion.coerce;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Offer.refusal;
import static io.github.joke.percolate.spi.Port.argument;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.Weights.NOOP;

// The default for a value that can be absent. It reads only the demand:
//
//   [coalesce] if the binding declares a defaultValue, over the argument of the target: requireNonNullElse for a
//   nullable value, and orElse for an Optional. The argument owns the declared source (design D4 of change
//   select-by-cost-only), so no route can ignore the default.
//
//   a refusal if a declared target that is not NULLABLE has a source that can be absent, and no default. Percolate
//   never generates a check that throws, so the author must decide (design D9 of change make-nullness-explicit). A
//   target of unknown nullness can still get a plan, and the refusal then has no effect.
//
// A default that is no literal of the target is refused.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class NullnessCrossing implements ExpansionStrategy {

    static final String DEFAULT_VALUE_KEY = "defaultValue";

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var target = demand.targetType();
        final var defaultInput = demand.directive().flatMap(directive -> directive.input(DEFAULT_VALUE_KEY));
        final var raw = defaultInput.flatMap(DirectiveInput::getValue);
        if (raw.isEmpty()) {
            return contradiction(demand, ctx).stream();
        }
        final var input = defaultInput.orElseThrow();
        final var coerced = coerce(raw.get(), target);
        if (coerced.isEmpty()) {
            return Stream.of(
                    refusal(input.getSubject(), "cannot coerce '" + raw.get() + "' to " + ctx.simpleName(target)));
        }
        return coalesce(target, coerced.get(), input, ctx).map(Offer::of);
    }

    // Why a source that can be absent does not feed the declared target. An Optional and a Stream can be empty, so they
    // accept each source.
    @VisibleForTesting
    Optional<Offer> contradiction(final ProduceDemand demand, final ResolveCtx ctx) {
        final var type = demand.targetType();
        if (demand.targetNullness() == NULLABLE || ctx.isOptional(type) || ctx.isStream(type)) {
            return Optional.empty();
        }
        return demand.source().filter(source -> source.canBeAbsent(ctx)).flatMap(source -> demand.declaredTarget()
                .map(target -> refusal(none(), message(target, source.getNullness() == NULLABLE))));
    }

    @VisibleForTesting
    String message(final String target, final boolean isNullable) {
        return "the source of " + target + " can be " + (isNullable ? "null" : "empty")
                + ", but the target is not @Nullable. Make the target @Nullable, declare a defaultValue in @Map, or add a"
                + " method " + (isNullable ? "that accepts null" : "with an Optional parameter");
    }

    // Both forms that can produce target: from a nullable value and from an Optional<T>.
    @VisibleForTesting
    Stream<OperationSpec> coalesce(
            final TypeMirror target, final CodeBlock literal, final DirectiveInput defaultInput, final ResolveCtx ctx) {
        final var specs = Stream.<OperationSpec>builder();
        if (ctx.isDeclared(target)) {
            specs.add(coalesceSpec(
                    argument(target, NULLABLE),
                    target,
                    inputs -> CodeBlock.of("$T.requireNonNullElse($L, $L)", Objects.class, inputs.single(), literal),
                    defaultInput));
        }
        optionalOf(target, ctx)
                .ifPresent(optional -> specs.add(coalesceSpec(
                        argument(optional, NON_NULL),
                        target,
                        inputs -> CodeBlock.of("$L$Z.orElse($L)", inputs.single(), literal),
                        defaultInput)));
        return specs.build();
    }

    @VisibleForTesting
    OperationSpec coalesceSpec(
            final Port port,
            final TypeMirror target,
            final OperationCodegen codegen,
            final DirectiveInput defaultInput) {
        return OperationSpec.of("coalesce", codegen, NOOP, List.of(port), target, NON_NULL)
                .withConsumed(Set.of(defaultInput));
    }

    // Optional<element> for a reference element, or empty (no Optional of a primitive).
    @VisibleForTesting
    Optional<TypeMirror> optionalOf(final TypeMirror element, final ResolveCtx ctx) {
        if (!ctx.isReferenceType(element)) {
            return Optional.empty();
        }
        final var optionalElement = ctx.typeElementNamed("java.util.Optional");
        if (optionalElement == null) {
            return Optional.empty();
        }
        return Optional.of(ctx.declaredType(optionalElement, element));
    }
}
