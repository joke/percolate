package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TextForm;
import io.github.joke.percolate.spi.builtins.text.FormChoice;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Weights.STEP;

// Gives the value of @Map(constant = "..."): if the goal has the option constant, the form of the target type gives the
// literal of the text, and the strategy gives one rule without premises, which states that it used the option. If the
// text is no literal, or the type has no form, it refuses with the position of the literal (design D1 of change
// decouple-engine-from-strategy-semantics). Without a constant it gives nothing.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ConstantValue implements ExpansionStrategy {

    static final String CONSTANT_KEY = "constant";

    private final FormChoice formChoice = new FormChoice();

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.option(CONSTANT_KEY).stream().flatMap(input -> input.getValue().stream()
                .flatMap(raw -> answers(input, raw, goal.target().getType(), ctx)));
    }

    @VisibleForTesting
    Stream<Answer> answers(
            final DirectiveInput input, final String raw, final TypeMirror target, final ResolveCtx ctx) {
        return formChoice.choose(
                ctx.textFormsOf(target),
                target,
                input.getSubject(),
                ctx,
                () -> Stream.of(refusal(input, raw, target, ctx)),
                form -> Stream.of(answerFor(form, input, raw, target, ctx)));
    }

    @VisibleForTesting
    Answer answerFor(
            final TextForm form,
            final DirectiveInput input,
            final String raw,
            final TypeMirror target,
            final ResolveCtx ctx) {
        return form.literal(raw, target, ctx)
                .<Answer>map(literal -> Rule.of(CONVERT, literal.toString(), STEP, inputs -> literal)
                        .withConsumed(Set.of(input)))
                .orElseGet(() -> refusal(input, raw, target, ctx));
    }

    @VisibleForTesting
    Answer refusal(final DirectiveInput input, final String raw, final TypeMirror target, final ResolveCtx ctx) {
        return Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(target));
    }
}
