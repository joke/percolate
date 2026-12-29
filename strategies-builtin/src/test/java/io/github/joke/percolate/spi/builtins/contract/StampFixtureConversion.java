package io.github.joke.percolate.spi.builtins.contract;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionStep;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Codegen.statements;

/** A conversion that gives statements and takes a name for a local variable. */
public final class StampFixtureConversion implements Conversion {

    private static final ClassName STAMP = ClassName.get("examples.contract", "Stamp");

    @Override
    public Stream<ConversionStep> conversions(final Goal goal, final ResolveCtx ctx) {
        final var text = ctx.typeElementNamed("java.lang.String");
        if (!ctx.isType(goal.target().getType(), "examples.contract.Stamp") || text == null) {
            return Stream.empty();
        }
        return Stream.of(ConversionStep.from(text.asType(), "stamp", statements(this::stamping)));
    }

    @VisibleForTesting
    CodeBlock stamping(final CodeContext code) {
        final var name = code.newName("source");
        return CodeBlock.builder()
                .addStatement("$T $N = $L", String.class, name, code.value())
                .addStatement("return new $T($N)", STAMP, name)
                .build();
    }
}
