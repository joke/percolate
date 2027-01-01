package io.github.joke.percolate.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionAnswer;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Gives the value of @Map(constant = "..."): if the goal has the option constant, the form of the target type gives the
// literal of the text, and the strategy gives one rule without premises, which states that it used the option. If the
// text is no literal, or the type has no form, it refuses with the position of the literal (design D1 of change
// decouple-engine-from-strategy-semantics). Without a constant it gives nothing.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ConstantValue implements Conversion {

    static final String CONSTANT_KEY = "constant";

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        return goal.option(CONSTANT_KEY).stream()
                .flatMap(input -> input.getValue().stream().flatMap(raw -> answers(input, raw, goal.target(), ctx)));
    }

    @VisibleForTesting
    Stream<ConversionAnswer> answers(
            final DirectiveInput input, final String raw, final TypeUse target, final ResolveCtx ctx) {
        return Stream.of(ctx.textForm(target)
                .map(form -> answerFor(form, input, raw, target, ctx))
                .orElseGet(() -> refusal(input, raw, target, ctx)));
    }

    @VisibleForTesting
    ConversionAnswer answerFor(
            final TextForm form,
            final DirectiveInput input,
            final String raw,
            final TypeUse target,
            final ResolveCtx ctx) {
        return form.literal(raw, target, ctx)
                .<ConversionAnswer>map(literal -> ConversionStep.constant(literal.toString(), code -> literal)
                        .consuming(Set.of(input)))
                .orElseGet(() -> refusal(input, raw, target, ctx));
    }

    @VisibleForTesting
    ConversionAnswer refusal(final DirectiveInput input, final String raw, final TypeUse target, final ResolveCtx ctx) {
        return Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(target));
    }
}
