package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.ScopeCodegen;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.reactor.MonoContainer.MONO;
import static io.github.joke.percolate.spi.Premise.present;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.ScopeCodegen.passingOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps a Mono into a Mono of an Optional, which also emits for an empty source. It is one step less than a map that
// wraps each value, and that one would stay empty.
@AutoService(Extension.class)
@NoArgsConstructor
public final class SingleOptional implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (!ctx.isType(target.getType(), MONO)) {
            return Stream.empty();
        }
        return ctx
                .containerOf(target.argument(0))
                .filter(optional -> ctx.isOptional(optional.getType().getType()))
                .stream()
                .flatMap(
                        optional -> goal
                                .source()
                                .flatMap(ctx::containerOf)
                                .filter(mono -> ctx.isType(mono.getType().getType(), MONO))
                                .stream()
                                .map(mono -> mapping(
                                        PRESENT,
                                        "singleOptional",
                                        STEP,
                                        codegen(ctx.isSameType(
                                                mono.element().getType(),
                                                optional.element().getType())),
                                        source(mono.getType()),
                                        present(mono.element(), optional.element()))));
    }

    // A Mono of an Optional of the same value needs no call of map.
    @VisibleForTesting
    ScopeCodegen codegen(final boolean isSame) {
        return passingOn(
                isSame,
                operand -> CodeBlock.of("$L$Z.singleOptional()", operand),
                (operand, variable, body) ->
                        CodeBlock.of("$L$Z.map($N -> $L)$Z.singleOptional()", operand, variable, body));
    }
}
