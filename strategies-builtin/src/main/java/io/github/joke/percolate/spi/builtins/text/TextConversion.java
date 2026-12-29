package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.Decline;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.AuthorMethods;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.Weights.LAST_RESORT;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static java.util.stream.Collectors.toUnmodifiableList;

// Converts the source of a goal to a text, and a text that is the source to the target, with the form of the other
// type. It is offered only for the source itself, so the result of a step never becomes a text, and a constant is not
// converted twice (design D3 of change add-text-conversions), and not beside a method of the author for the pair. Each
// rule is a last resort: every route through methods of the author wins. A text can be wrong, so a rule from a text is
// also partial.
@AutoService(Extension.class)
@NoArgsConstructor
public final class TextConversion implements ExpansionStrategy {

    private static final String STRING = "java.lang.String";

    private final FormChoice formChoice = new FormChoice();
    private final AuthorMethods authorMethods = new AuthorMethods();

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.source().stream().flatMap(source -> answers(source.withNullness(NON_NULL), goal.target(), ctx));
    }

    // Exactly one side is a String; the form belongs to the other one.
    @VisibleForTesting
    Stream<Answer> answers(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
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
                () -> Stream.of(unknown(toText, type, ctx)),
                form -> toText
                        ? directed(source, target, false, value -> form.toText(value, type, ctx), ctx)
                        : directed(source, target, true, value -> form.fromText(value, type, ctx), ctx));
    }

    // No form says how the text of the type is written or read.
    @VisibleForTesting
    Answer unknown(final boolean toText, final TypeMirror type, final ResolveCtx ctx) {
        final var direction = toText ? "writes no text for " : "reads no text as ";
        return Decline.of("a text conversion", "percolate " + direction + ctx.simpleName(type));
    }

    // A form can have one direction only. Then a method of the author is the way to the other one.
    @VisibleForTesting
    Stream<Answer> directed(
            final TypeUse source,
            final TypeUse target,
            final boolean partial,
            final Function<CodeBlock, Optional<CodeBlock>> direction,
            final ResolveCtx ctx) {
        final var offered = rule(source, target, partial, direction).collect(toUnmodifiableList());
        return offered.isEmpty() ? Stream.of(noDirection(source, target)) : offered.stream();
    }

    @VisibleForTesting
    Answer noDirection(final TypeUse source, final TypeUse target) {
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
    Stream<Answer> rule(
            final TypeUse source,
            final TypeUse target,
            final boolean partial,
            final Function<CodeBlock, Optional<CodeBlock>> direction) {
        final OperationCodegen codegen =
                inputs -> direction.apply(inputs.single()).orElseThrow();
        return direction.apply(CodeBlock.of("")).stream().map(offered -> Rule.of(
                        CONVERT,
                        conversion(source.getType(), target.getType()),
                        LAST_RESORT,
                        codegen,
                        Premise.source(source))
                .withPartial(partial));
    }
}
