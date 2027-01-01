package io.github.joke.percolate.reactorblocking;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Body;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Premise.present;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;

// Blocks for the value of a Mono: into an Optional, or into a @Nullable target. An empty Mono gives an empty Optional
// or null.
@AutoService(Extension.class)
@NoArgsConstructor
public final class BlockingMono implements RuleStrategy {

    private static final String MONO = "reactor.core.publisher.Mono";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (ctx.isType(target, MONO)) {
            return Stream.empty();
        }
        return goal
                .source()
                .filter(source -> !source.isNullable())
                .flatMap(ctx::containerOf)
                .filter(view -> ctx.isType(view.getType(), MONO))
                .stream()
                .flatMap(mono -> ruleFor(mono, target, ctx).stream());
    }

    @VisibleForTesting
    Optional<Rule> ruleFor(final ContainerView mono, final TypeUse target, final ResolveCtx ctx) {
        final var optional = ctx.containerOf(target.withNullness(NON_NULL))
                .filter(view -> ctx.isType(view.getType(), "java.util.Optional"));
        if (optional.isPresent()) {
            return optional.map(view -> optionalRule(mono, view, ctx));
        }
        return target.isNullable() ? Optional.of(rule(mono, target, intoNullable())) : Optional.empty();
    }

    // A presence inside of a Mono is flattened, unless the elements of the Optional are presence types too.
    @VisibleForTesting
    Rule optionalRule(final ContainerView mono, final ContainerView optional, final ResolveCtx ctx) {
        final var element = optional.element();
        if (isPresence(mono.element(), ctx) && !isPresence(element, ctx)) {
            return rule(mono, optional.getType(), flattened());
        }
        return rule(mono, element, intoOptional());
    }

    @VisibleForTesting
    boolean isPresence(final TypeUse type, final ResolveCtx ctx) {
        return ctx.containerOf(type).filter(ContainerView::isPresence).isPresent();
    }

    @VisibleForTesting
    Codegen flattened() {
        return code -> CodeBlock.of(
                "$L$Z.blockOptional()$Z.flatMap($L)", code.value(), code.body().lambda());
    }

    // The source is asked before the body, so the names of the source are taken first.
    @VisibleForTesting
    Codegen intoOptional() {
        return code -> blockedOptional(code.value(), code.body());
    }

    @VisibleForTesting
    CodeBlock blockedOptional(final CodeBlock operand, final Body body) {
        return body.isIdentity()
                ? CodeBlock.of("$L$Z.blockOptional()", operand)
                : CodeBlock.of("$L$Z.blockOptional()$Z.map($L)", operand, body.lambda());
    }

    @VisibleForTesting
    Codegen intoNullable() {
        return code -> blockedOrNull(code.value(), code.body());
    }

    @VisibleForTesting
    CodeBlock blockedOrNull(final CodeBlock operand, final Body body) {
        return body.isIdentity()
                ? CodeBlock.of("$L$Z.block()", operand)
                : CodeBlock.of("$L$Z.blockOptional()$Z.map($L)$Z.orElse(null)", operand, body.lambda());
    }

    @VisibleForTesting
    Rule rule(final ContainerView mono, final TypeUse content, final Codegen codegen) {
        return Rule.of(PRESENT, "block", STEP, codegen, source(mono.getType()), present(mono.element(), content));
    }
}
