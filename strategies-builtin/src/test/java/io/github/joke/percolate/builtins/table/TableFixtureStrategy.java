package io.github.joke.percolate.builtins.table;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Premise.each;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;

/**
 * Test-only strategy of a third party for its own type with keys and values, {@code tables.Table}. It is inert
 * for each other type.
 */
public final class TableFixtureStrategy implements RuleStrategy {

    private static final String TABLE = "tables.Table";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        return goal.source().stream()
                .filter(from -> ctx.isType(from, TABLE) && ctx.isType(target, TABLE))
                .map(from -> Rule.of(
                        EACH,
                        "table",
                        STEP,
                        new Cells(ctx.erasure(target).getType()),
                        source(from),
                        each("key", from.argument(0), target.argument(0)),
                        each("value", from.argument(1), target.argument(1))));
    }

    private static final class Cells implements Codegen {

        private final TypeMirror table;

        Cells(final TypeMirror table) {
            this.table = table;
        }

        @Override
        public CodeBlock render(final CodeContext code) {
            final var source = code.value();
            final var entry = code.newName("entry");
            final var key = code.body("key", CodeBlock.of("$N.getKey()", entry));
            final var value = code.body("value", CodeBlock.of("$N.getValue()", entry));
            return CodeBlock.of(
                    "new $T<>($L.cells().entrySet().stream().collect($T.toMap($N -> $L, $N -> $L)))",
                    table,
                    source,
                    Collectors.class,
                    entry,
                    key.value(),
                    entry,
                    value.value());
        }
    }
}
