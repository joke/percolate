package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionAnswer;
import io.github.joke.percolate.spi.ConversionStep;
import io.github.joke.percolate.spi.Decline;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.AuthorMethods;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.Weights.LAST_RESORT;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;

// Converts the source of a goal to a text, and a text that is the source to the target, with the form of the other
// type. It is offered only for the source itself, so the result of a step never becomes a text, and a constant is not
// converted twice (design D3 of change add-text-conversions), and not beside a method of the author for the pair. Each
// rule is a last resort: every route through methods of the author wins. A text can be wrong, so a rule from a text is
// also partial.
@AutoService(Extension.class)
@NoArgsConstructor
public final class TextConversion implements Conversion {

    private static final String STRING = "java.lang.String";

    private final FormChoice formChoice = new FormChoice();
    private final AuthorMethods authorMethods = new AuthorMethods();

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        return goal.source().stream().flatMap(source -> answers(source.withNullness(NON_NULL), goal.target(), ctx));
    }

    // Exactly one side is a String; the form belongs to the other one.
    @VisibleForTesting
    Stream<ConversionAnswer> answers(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        final var toText = ctx.isType(target.getType(), STRING);
        if (!offers(toText, source.getType(), target.getType(), ctx)) {
            return Stream.empty();
        }
        final var type = toText ? source.getType() : target.getType();
        return formChoice.choose(
                ctx.textFormsOf(type),
                type,
                none(),
                ctx,
                clash -> clash,
                () -> Stream.of(unknown(toText, type, ctx)),
                form -> toText
                        ? directed(source, target, false, form.toText(type, ctx))
                        : directed(source, target, true, form.fromText(type, ctx)));
    }

    @VisibleForTesting
    ConversionAnswer unknown(final boolean toText, final TypeMirror type, final ResolveCtx ctx) {
        final var direction = toText ? "writes no text for " : "reads no text as ";
        return Decline.of("a text conversion", "percolate " + direction + ctx.simpleName(type));
    }

    // A form can have one direction only. Then a method of the author is the way to the other one.
    @VisibleForTesting
    Stream<ConversionAnswer> directed(
            final TypeUse source, final TypeUse target, final boolean partial, final Optional<Codegen> direction) {
        return Stream.of(direction
                .<ConversionAnswer>map(code -> step(source, target, partial, code))
                .orElseGet(() -> noDirection(source, target)));
    }

    @VisibleForTesting
    ConversionAnswer noDirection(final TypeUse source, final TypeUse target) {
        return Decline.of("a text conversion", "the text form cannot convert " + source.text() + " to " + target.text())
                .correcting("Add a method such as '" + target.text() + " convert(" + source.text() + " source)'");
    }

    // One side is a String and the other one is not, and the author has no method for the pair.
    @VisibleForTesting
    boolean offers(final boolean toText, final TypeMirror source, final TypeMirror target, final ResolveCtx ctx) {
        return toText != ctx.isType(source, STRING) && !authorMethods.converts(source, target, ctx);
    }

    // Whether the form has the direction does not depend on the value, so it is asked one time without one.

    @VisibleForTesting
    ConversionStep step(final TypeUse source, final TypeUse target, final boolean partial, final Codegen code) {
        return ConversionStep.ofSource(source, conversion(source.getType(), target.getType()), code)
                .weighing(LAST_RESORT)
                .asPartial(partial);
    }
}
