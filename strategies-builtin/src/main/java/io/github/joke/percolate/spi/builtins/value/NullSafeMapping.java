package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.present;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;

// The null-safe mapping of a source that can be absent to a nullable target. It is for a nullable value what
// Optional.map
// is for an Optional: the content converts the value that is present, and an absent value gives null.
//
// The source of the content is never null, so the content starts no second mapping of the same source.
//
// The mapping of an Optional weighs slightly more than Optional.map alone, so a default is applied with orElse, and
// slightly less than orElse(null) followed by a conversion, so the conversion runs only for a value that is present. If
// the present value already has the target type, orElse(null) alone is the better code, so the mapping weighs more.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class NullSafeMapping implements ExpansionStrategy {

    private static final int CONVERSION = CONTAINER + TIE_BREAK;
    private static final int IDENTITY = CONTAINER + 3 * TIE_BREAK;
    private static final ScopeCodegen NULLABLE_VALUE = (operand, var, body) ->
            CodeBlock.of("$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)", Optional.class, operand, var, body);
    private static final ScopeCodegen OPTIONAL_VALUE =
            (operand, var, body) -> CodeBlock.of("$L$Z.map($N -> $L)$Z.orElse(null)", operand, var, body);

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        if (!goal.target().isNullable()) {
            return Stream.empty();
        }
        return goal.source().stream()
                .filter(source -> source.canBeAbsent(ctx))
                .map(source -> mappingOf(source, goal.target(), ctx));
    }

    @VisibleForTesting
    Rule mappingOf(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        if (source.isNullable()) {
            return mapping(
                    "nullSafe",
                    CONTAINER,
                    NULLABLE_VALUE,
                    Premise.source(source),
                    present(source.withNullness(NON_NULL), target));
        }
        final var content = source.argument(0).withNullness(NON_NULL);
        final var weight = ctx.isSameType(content.getType(), target.getType()) ? IDENTITY : CONVERSION;
        return mapping("map(…).orElse(null)", weight, OPTIONAL_VALUE, Premise.source(source), present(content, target));
    }
}
