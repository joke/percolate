package io.github.joke.percolate.builtins.lookup;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionStep;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.ConversionStep.constant;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;
import static java.util.stream.Collectors.joining;

/**
 * A conversion that writes the types that it finds by their names into generated code. The target
 * {@code examples.lookup.Answer} gets the found types, and {@code examples.lookup.Wrong} asks with a wrong number of
 * arguments.
 */
public final class LookupFixtureConversion implements Conversion {

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        if (ctx.isType(goal.target(), "examples.lookup.Wrong")) {
            return Stream.of(step(
                    found(ctx, "java.util.Map", found(ctx, "java.lang.String")).text()));
        }
        return Stream.of(goal.target())
                .filter(target -> ctx.isType(target, "examples.lookup.Answer"))
                .map(target -> step(answers(target, ctx)));
    }

    @VisibleForTesting
    ConversionStep step(final String text) {
        return constant("lookup", code -> CodeBlock.of("new examples.lookup.Answer($S)", text));
    }

    @VisibleForTesting
    String answers(final TypeUse target, final ResolveCtx ctx) {
        final var string = found(ctx, "java.lang.String");
        final var number = found(ctx, "java.lang.Long");
        final var raw = found(ctx, "java.util.Map");
        final var inner = ctx.members(target)
                .filter(member -> "inner".equals(member.getName()))
                .map(Member::getType)
                .findFirst()
                .orElseThrow();
        return Stream.of(
                        found(ctx, "java.util.Optional", string.withNullness(NULLABLE))
                                .text(),
                        raw.text() + " " + raw.getArguments().size(),
                        String.valueOf(ctx.typeNamed("no.such.Type").isPresent()),
                        found(ctx, "examples.lookup.Outer.Nested", number).text(),
                        found(ctx, "examples.lookup.Outer.Inner").text(),
                        // text() names the inner class in full here, so the type of the compiler is shown
                        ctx.withArguments(inner, number).getType().toString())
                .collect(joining(" | "));
    }

    @VisibleForTesting
    TypeUse found(final ResolveCtx ctx, final String name, final TypeUse... arguments) {
        return ctx.typeNamed(name, arguments).orElseThrow();
    }
}
