package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.LiteralCoercion.coerce;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Weights.STEP;

// Produces a @Map(constant = "...") target value: on a demand whose directive declares a present "constant"
// input, it coerces the raw literal to the demanded type via LiteralCoercion and, on success, emits a single
// zero-port OperationSpec (legitimately vacuously SAT) whose OperationCodegen renders the coerced literal,
// producing a NON_NULL Value, stamping the "constant" input consumed. It emits nothing when no constant is
// present (not mine); when the constant cannot be coerced it refuses (design D1 of change decouple-engine-from-
// strategy-semantics), carrying the "constant" input's own io.github.joke.percolate.spi.Subject so the deepest-
// miss renderer can position the message at the offending literal. It is myopic: it reads only the demand,
// never the graph.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ConstantValue implements ExpansionStrategy {

    static final String CONSTANT_KEY = "constant";

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var target = demand.target().withNullness(NON_NULL);
        return demand.directive()
                .flatMap(directive -> directive.input(CONSTANT_KEY))
                .flatMap(input -> input.getValue().map(raw -> offerFor(input, raw, target, ctx)))
                .map(Stream::of)
                .orElseGet(Stream::empty);
    }

    @VisibleForTesting
    Offer offerFor(final DirectiveInput input, final String raw, final TypeUse target, final ResolveCtx ctx) {
        return coerce(raw, target.getType())
                .<Offer>map(literal -> Offer.of(constantSpec(target, literal, input)))
                .orElseGet(() -> Offer.refusal(
                        input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(target.getType())));
    }

    @VisibleForTesting
    OperationSpec constantSpec(final TypeUse target, final CodeBlock literal, final DirectiveInput input) {
        final OperationCodegen codegen = inputs -> literal;
        return OperationSpec.of(literal.toString(), codegen, STEP, List.of(), target)
                .withConsumed(Set.of(input));
    }
}
