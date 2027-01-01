package io.github.joke.percolate.builtins.contract;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.ClassName.bestGuess;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.code.Codegen.statements;
import static io.github.joke.percolate.spi.conversion.Premise.each;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;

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
        final var text = ctx.typeNamed("java.lang.String");
        if (text.isEmpty() || !ctx.isType(goal.target(), SIFTED_TYPE)) {
            return Stream.empty();
        }
        final var code = statements(context -> CodeBlock.of(
                "return $T.of($L.stream()$Z.map($L));\n",
                bestGuess(SIFTED_TYPE),
                context.value(),
                context.body().lambda()));
        final var element = each(source.argument(0), text.orElseThrow());
        return Stream.of(Rule.of(EACH, "sift", STEP, code, Premise.source(source), element));
    }

    @VisibleForTesting
    Stream<Rule> probe(final Goal goal, final TypeUse source, final ResolveCtx ctx) {
        final var sifted = ctx.typeNamed(SIFTED_TYPE);
        final var content = sifted.flatMap(type -> ctx.typeNamed("java.util.Optional", type));
        if (content.isEmpty() || !ctx.isType(goal.target(), PROBE_TYPE)) {
            return Stream.empty();
        }
        final var element = each(source.argument(0), content.orElseThrow());
        return Stream.of(Rule.of(EACH, "probe", STEP, this::apart, Premise.source(source), element));
    }

    @VisibleForTesting
    Stream<Rule> trial(final Goal goal, final TypeUse source, final ResolveCtx ctx) {
        final var sifted = ctx.typeNamed(SIFTED_TYPE);
        if (sifted.isEmpty() || !ctx.isType(goal.target(), TRIAL_TYPE)) {
            return Stream.empty();
        }
        final var element = each(source.argument(0), sifted.orElseThrow());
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
