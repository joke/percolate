package io.github.joke.percolate.spi.builtins.table;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.EntryCodegen;
import io.github.joke.percolate.spi.EntryRenderContext;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;

import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Weights.STEP;

/**
 * Test-only strategy of a third party for its own type with keys and values, {@code tables.Table}. It is inert
 * for each other type.
 */
public final class TableFixtureStrategy implements ExpansionStrategy {

    private static final String TABLE = "tables.Table";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        return goal.source().stream()
                .filter(from -> ctx.isType(from.getType(), TABLE) && ctx.isType(target.getType(), TABLE))
                .map(from -> Rule.entries(
                        "table",
                        STEP,
                        new Cells(ctx.erasure(target.getType())),
                        source(from),
                        each("key", from.argument(0), target.argument(0)),
                        each("value", from.argument(1), target.argument(1))));
    }

    private static final class Cells implements EntryCodegen {

        private final TypeMirror table;

        Cells(final TypeMirror table) {
            this.table = table;
        }

        @Override
        public CodeBlock key(final String entry) {
            return CodeBlock.of("$N.getKey()", entry);
        }

        @Override
        public CodeBlock value(final String entry) {
            return CodeBlock.of("$N.getValue()", entry);
        }

        @Override
        public CodeBlock weave(final EntryRenderContext context) {
            return CodeBlock.of(
                    "new $T<>($L.cells().entrySet().stream().collect($T.toMap($N -> $L, $N -> $L)))",
                    table,
                    context.source(),
                    Collectors.class,
                    context.entry(),
                    context.key().getValue(),
                    context.entry(),
                    context.value().getValue());
        }
    }
}
