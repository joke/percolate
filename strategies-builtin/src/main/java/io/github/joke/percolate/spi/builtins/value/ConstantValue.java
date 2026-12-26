package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.LiteralCoercion.coerce;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Weights.STEP;

// Gives the value of @Map(constant = "..."): if the goal has the option constant, it converts the literal to the target
// type with LiteralCoercion and gives one rule without premises, which states that it used the option. If the literal
// cannot be converted, it refuses with the position of the literal (design D1 of change decouple-engine-from-strategy-
// semantics). Without a constant it gives nothing.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ConstantValue implements ExpansionStrategy {

    static final String CONSTANT_KEY = "constant";

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.option(CONSTANT_KEY).stream().flatMap(input -> input.getValue().stream()
                .map(raw -> answerFor(input, raw, goal.target().getType(), ctx)));
    }

    @VisibleForTesting
    Answer answerFor(final DirectiveInput input, final String raw, final TypeMirror target, final ResolveCtx ctx) {
        return coerce(raw, target)
                .<Answer>map(literal -> Rule.of(CONVERT, literal.toString(), STEP, inputs -> literal)
                        .withConsumed(Set.of(input)))
                .orElseGet(() ->
                        Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(target)));
    }
}
