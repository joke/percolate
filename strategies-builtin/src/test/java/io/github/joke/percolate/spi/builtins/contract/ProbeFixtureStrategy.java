package io.github.joke.percolate.spi.builtins.contract;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import io.github.joke.percolate.spi.TypeUse;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.ClassName.bestGuess;
import static io.github.joke.percolate.spi.Codegen.statements;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;

/**
 * Three rules with a body. {@code Sift} gives statements, so it is a helper method where an expression is necessary.
 * {@code Probe} asks its body for the lambda and then renders it apart, so the body is rendered two times.
 * {@code Trial} asks for the value apart first and then uses only the lambda, for a body that gives statements.
 */
public final class ProbeFixtureStrategy implements RuleStrategy {

    private static final String SIFTED_TYPE = "examples.contract.Sifted";
    private static final String PROBE_TYPE = "examples.contract.Probe";
    private static final String TRIAL_TYPE = "examples.contract.Trial";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.source().filter(type -> !type.getArguments().isEmpty()).stream()
                .flatMap(
                        source -> Stream.of(sift(goal, source, ctx), probe(goal, source, ctx), trial(goal, source, ctx))
                                .flatMap(Function.identity()));
    }

    @VisibleForTesting
    Stream<Rule> sift(final Goal goal, final TypeUse source, final ResolveCtx ctx) {
        final var text = ctx.typeElementNamed("java.lang.String");
        if (text == null || !ctx.isType(goal.target().getType(), SIFTED_TYPE)) {
            return Stream.empty();
        }
        final var code = statements(context -> CodeBlock.of(
                "return $T.of($L.stream()$Z.map($L));\n",
                bestGuess(SIFTED_TYPE),
                context.value(),
                context.body().lambda()));
        final var element = each(source.argument(0), nonNull(text.asType()));
        return Stream.of(Rule.of(EACH, "sift", STEP, code, Premise.source(source), element));
    }

    @VisibleForTesting
    Stream<Rule> probe(final Goal goal, final TypeUse source, final ResolveCtx ctx) {
        final var sifted = ctx.typeElementNamed(SIFTED_TYPE);
        final var optional = ctx.typeElementNamed("java.util.Optional");
        if (sifted == null || optional == null || !ctx.isType(goal.target().getType(), PROBE_TYPE)) {
            return Stream.empty();
        }
        final var content = nonNull(ctx.declaredType(optional, sifted.asType()), nonNull(sifted.asType()));
        final var element = each(source.argument(0), content);
        return Stream.of(Rule.of(EACH, "probe", STEP, this::apart, Premise.source(source), element));
    }

    @VisibleForTesting
    Stream<Rule> trial(final Goal goal, final TypeUse source, final ResolveCtx ctx) {
        final var sifted = ctx.typeElementNamed(SIFTED_TYPE);
        if (sifted == null || !ctx.isType(goal.target().getType(), TRIAL_TYPE)) {
            return Stream.empty();
        }
        final var element = each(source.argument(0), nonNull(sifted.asType()));
        return Stream.of(Rule.of(EACH, "trial", STEP, this::valueFirst, Premise.source(source), element));
    }

    @VisibleForTesting
    CodeBlock valueFirst(final CodeContext context) {
        final var operand = context.value();
        final var body = context.body();
        if (body.value().isEmpty()) {
            return operand;
        }
        return CodeBlock.of("$T.of($L.stream()$Z.map($L))", bestGuess(TRIAL_TYPE), operand, body.lambda());
    }

    @VisibleForTesting
    CodeBlock apart(final CodeContext context) {
        final var operand = context.value();
        final var body = context.body();
        final var lambda = body.lambda();
        if (lambda.isEmpty()) {
            return operand;
        }
        return CodeBlock.of(
                "$T.of($L.stream()$Z.map($N -> $L))", bestGuess(PROBE_TYPE), operand, body.variable(), body.value());
    }
}
