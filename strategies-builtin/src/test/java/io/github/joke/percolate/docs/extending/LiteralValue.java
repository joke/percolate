package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Weights;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;

// tag::strategy[]
// The strategy side reads only the "literal" key LiteralDirectiveReader published — exactly how the
// built-in ConstantValue reads "constant". It never learns @Literal exists.
public final class LiteralValue implements ExpansionStrategy {

    static final String LITERAL_KEY = "literal";

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.option(LITERAL_KEY).stream().flatMap(input -> input.getValue().stream()
                .map(raw -> answerFor(input, raw, goal.target().getType(), ctx)));
    }

    // The form of the target type says what the text stands for. Two forms for one type give no literal here.
    static Answer answerFor(
            final DirectiveInput input, final String raw, final TypeMirror target, final ResolveCtx ctx) {
        final var forms = ctx.textFormsOf(target);
        return forms.stream()
                .filter(form -> forms.size() == 1)
                .findFirst()
                .flatMap(form -> form.literal(raw, target, ctx))
                .<Answer>map(literal -> Rule.of(Rule.Kind.CONVERT, literal.toString(), Weights.STEP, inputs -> literal)
                        .withConsumed(Set.of(input)))
                .orElseGet(() -> Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + target));
    }
}
// end::strategy[]
