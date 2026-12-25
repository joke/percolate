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
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.option(CONSTANT_KEY).stream().flatMap(input -> input.getValue().stream()
                .map(raw -> answerFor(input, raw, goal.target().getType(), ctx)));
    }

    @VisibleForTesting
    Answer answerFor(final DirectiveInput input, final String raw, final TypeMirror target, final ResolveCtx ctx) {
        return coerce(raw, target)
                .<Answer>map(literal ->
                        Rule.of(literal.toString(), STEP, inputs -> literal).withConsumed(Set.of(input)))
                .orElseGet(() ->
                        Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(target)));
    }
}
