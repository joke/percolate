package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Body;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.reactor.MonoContainer.MONO;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Premise.present;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.PRESENT;

// Maps a Mono into a Mono of an Optional, which also emits for an empty source. It is one step less than a map that
// wraps each value, and that one would stay empty.
@AutoService(Extension.class)
@NoArgsConstructor
public final class SingleOptional implements RuleStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (!ctx.isType(target, MONO)) {
            return Stream.empty();
        }
        return ctx
                .containerOf(target.argument(0))
                .filter(optional -> ctx.isType(optional.getType(), "java.util.Optional"))
                .stream()
                .flatMap(optional ->
                        goal
                                .source()
                                .flatMap(ctx::containerOf)
                                .filter(mono -> ctx.isType(mono.getType(), MONO))
                                .stream()
                                .map(mono -> Rule.of(
                                        PRESENT,
                                        "singleOptional",
                                        STEP,
                                        singleOptional(),
                                        source(mono.getType()),
                                        present(mono.element(), optional.element()))));
    }

    @VisibleForTesting
    Codegen singleOptional() {
        return code -> optionalOfContent(code.value(), code.body());
    }

    @VisibleForTesting
    CodeBlock optionalOfContent(final CodeBlock operand, final Body body) {
        return body.isIdentity()
                ? CodeBlock.of("$L$Z.singleOptional()", operand)
                : CodeBlock.of("$L$Z.map($L)$Z.singleOptional()", operand, body.lambda());
    }
}
