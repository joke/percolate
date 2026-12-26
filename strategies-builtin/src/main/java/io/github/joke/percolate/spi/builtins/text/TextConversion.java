package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ExpansionStrategy;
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

// Converts the source of a goal to a text, and a text that is the source to the target, with the form of the other
// type. It is offered only for the source itself, so the result of a step never becomes a text, and a constant is not
// converted twice (design D3 of change add-text-conversions), and not beside a method of the author for the pair. Each
// rule is a last resort: every route through methods of the author wins. A text can be wrong, so a rule from a text is
// also partial.
@AutoService(ExpansionStrategy.class)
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
                Stream::empty,
                form -> toText
                        ? rule(source, target, false, value -> form.toText(value, type, ctx))
                        : rule(source, target, true, value -> form.fromText(value, type, ctx)));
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
