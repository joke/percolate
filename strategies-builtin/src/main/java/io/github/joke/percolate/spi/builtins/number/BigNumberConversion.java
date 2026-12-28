package io.github.joke.percolate.spi.builtins.number;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.Decline;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.builtins.AuthorMethods;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.LAST_RESORT;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static java.util.stream.Stream.concat;
import static javax.lang.model.type.TypeKind.BYTE;
import static javax.lang.model.type.TypeKind.CHAR;
import static javax.lang.model.type.TypeKind.DOUBLE;
import static javax.lang.model.type.TypeKind.FLOAT;
import static javax.lang.model.type.TypeKind.LONG;
import static javax.lang.model.type.TypeKind.SHORT;

// A number to BigInteger and BigDecimal (design D7 of change add-text-conversions). It is offered only if the source of
// the goal is a number, so that an unrelated method does not take over the conversion of a different value, and not
// beside a method of the author for the pair. Each step is a last resort, so every route through methods of the author
// wins. A smaller integer reaches long first, which is total. A float has its own step: through double, 0.1f would
// become 0.10000000149011612. NaN and infinity have no BigDecimal, so the steps from a floating point number are
// partial.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class BigNumberConversion implements ExpansionStrategy {

    private static final ClassName INTEGER = ClassName.get(BigInteger.class);
    private static final ClassName DECIMAL = ClassName.get(BigDecimal.class);

    private static final Set<TypeKind> NUMERIC_KINDS = Set.of(BYTE, SHORT, CHAR, TypeKind.INT, LONG, FLOAT, DOUBLE);

    private static final Set<String> NUMBER_CLASSES = Set.of(
            "java.lang.Byte",
            "java.lang.Short",
            "java.lang.Character",
            "java.lang.Integer",
            "java.lang.Long",
            "java.lang.Float",
            "java.lang.Double",
            "java.math.BigInteger");

    private final AuthorMethods authorMethods = new AuthorMethods();

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.source().stream()
                .flatMap(source -> numberRules(source.getType(), goal.target().getType(), ctx));
    }

    @VisibleForTesting
    Stream<Answer> numberRules(final TypeMirror source, final TypeMirror target, final ResolveCtx ctx) {
        if (ctx.isType(target, BigInteger.class.getName())) {
            return offered(source, target, ctx, this::integers);
        }
        return ctx.isType(target, BigDecimal.class.getName())
                ? offered(source, target, ctx, this::decimals)
                : Stream.empty();
    }

    // Only a number is converted, and not beside a method of the author for the pair.
    @VisibleForTesting
    Stream<Answer> offered(
            final TypeMirror source,
            final TypeMirror target,
            final ResolveCtx ctx,
            final BiFunction<TypeMirror, ResolveCtx, Stream<Rule>> rules) {
        if (authorMethods.converts(source, target, ctx)) {
            return Stream.empty();
        }
        return isNumber(source, ctx)
                ? rules.apply(target, ctx).map(Answer.class::cast)
                : Stream.of(noNumber(source, target, ctx));
    }

    @VisibleForTesting
    Answer noNumber(final TypeMirror source, final TypeMirror target, final ResolveCtx ctx) {
        return Decline.of(
                "a number conversion",
                "only the numbers of Java are converted to " + ctx.simpleName(target) + ", and "
                        + ctx.simpleName(source) + " is none of them");
    }

    @VisibleForTesting
    boolean isNumber(final TypeMirror type, final ResolveCtx ctx) {
        return NUMERIC_KINDS.contains(ctx.kind(type)) || NUMBER_CLASSES.contains(ctx.qualifiedName(type));
    }

    @VisibleForTesting
    Stream<Rule> integers(final TypeMirror target, final ResolveCtx ctx) {
        return Stream.of(step(ctx.primitiveType(LONG), target, CodeBlock.of("$T.valueOf", INTEGER), false));
    }

    @VisibleForTesting
    Stream<Rule> decimals(final TypeMirror target, final ResolveCtx ctx) {
        final var valueOf = CodeBlock.of("$T.valueOf", DECIMAL);
        final var constructor = CodeBlock.of("new $T", DECIMAL);
        final var integers = Stream.ofNullable(ctx.typeElementNamed(BigInteger.class.getName()))
                .map(element -> step(element.asType(), target, constructor, false));
        final var numbers = Stream.of(
                step(ctx.primitiveType(LONG), target, valueOf, false),
                step(ctx.primitiveType(DOUBLE), target, valueOf, true),
                floatStep(ctx.primitiveType(FLOAT), target));
        return concat(numbers, integers);
    }

    @VisibleForTesting
    Rule step(final TypeMirror from, final TypeMirror target, final CodeBlock call, final boolean partial) {
        return rule(from, target, inputs -> CodeBlock.of("$L($L)", call, inputs.single()), partial);
    }

    @VisibleForTesting
    Rule floatStep(final TypeMirror from, final TypeMirror target) {
        final OperationCodegen codegen =
                inputs -> CodeBlock.of("new $T($T.toString($L))", DECIMAL, ClassName.get(Float.class), inputs.single());
        return rule(from, target, codegen, true);
    }

    @VisibleForTesting
    Rule rule(final TypeMirror from, final TypeMirror target, final OperationCodegen codegen, final boolean partial) {
        return Rule.of(CONVERT, conversion(from, target), LAST_RESORT, codegen, Premise.from(nonNull(from)))
                .withPartial(partial);
    }
}
