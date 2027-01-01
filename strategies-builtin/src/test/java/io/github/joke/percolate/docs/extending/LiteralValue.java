package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionAnswer;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Set;
import java.util.stream.Stream;

// tag::strategy[]
// The strategy side reads only the "literal" key LiteralDirectiveReader published — exactly how the
// built-in ConstantValue reads "constant". It never learns @Literal exists.
public final class LiteralValue implements Conversion {

    static final String LITERAL_KEY = "literal";

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        return goal.option(LITERAL_KEY).stream()
                .flatMap(input -> input.getValue().stream().map(raw -> answerFor(input, raw, goal.target(), ctx)));
    }

    // The form of the target type says what the text stands for. Percolate refuses a type with two forms itself.
    static ConversionAnswer answerFor(
            final DirectiveInput input, final String raw, final TypeUse target, final ResolveCtx ctx) {
        return ctx.textForm(target)
                .flatMap(form -> form.literal(raw, target, ctx))
                .<ConversionAnswer>map(literal -> ConversionStep.constant(literal.toString(), code -> literal)
                        .consuming(Set.of(input)))
                .orElseGet(() -> Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + target.getType()));
    }
}
// end::strategy[]
