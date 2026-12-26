package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.LiteralCoercion;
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
                .map(raw -> answerFor(input, raw, goal.target().getType())));
    }

    static Answer answerFor(final DirectiveInput input, final String raw, final TypeMirror target) {
        return LiteralCoercion.coerce(raw, target)
                .<Answer>map(literal -> Rule.of(Rule.Kind.CONVERT, literal.toString(), Weights.STEP, inputs -> literal)
                        .withConsumed(Set.of(input)))
                .orElseGet(() -> Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + target));
    }
}
// end::strategy[]
