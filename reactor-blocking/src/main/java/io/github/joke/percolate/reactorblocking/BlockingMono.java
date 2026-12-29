package io.github.joke.percolate.reactorblocking;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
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
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.ScopeCodegen.passingOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Blocks for the value of a Mono: into an Optional, or into a @Nullable target. An empty Mono gives an empty Optional
// or null.
@AutoService(Extension.class)
@NoArgsConstructor
public final class BlockingMono implements ExpansionStrategy {

    private static final String MONO = "reactor.core.publisher.Mono";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (ctx.isType(target.getType(), MONO)) {
            return Stream.empty();
        }
        return goal
                .source()
                .filter(source -> !source.isNullable())
                .flatMap(ctx::containerOf)
                .filter(view -> ctx.isType(view.getType().getType(), MONO))
                .stream()
                .flatMap(mono -> ruleFor(mono, target, ctx).stream());
    }

    @VisibleForTesting
    Optional<Rule> ruleFor(final ContainerView mono, final TypeUse target, final ResolveCtx ctx) {
        final var optional = ctx.containerOf(target.withNullness(NON_NULL))
                .filter(view -> ctx.isOptional(view.getType().getType()));
        if (optional.isPresent()) {
            return optional.map(view -> optionalRule(mono, view, ctx));
        }
        return target.isNullable()
                ? Optional.of(rule(mono, target, intoNullable(isSame(mono, target, ctx))))
                : Optional.empty();
    }

    // A presence inside of a Mono is flattened, unless the elements of the Optional are presence types too.
    @VisibleForTesting
    Rule optionalRule(final ContainerView mono, final ContainerView optional, final ResolveCtx ctx) {
        final var element = optional.element();
        if (isPresence(mono.element(), ctx) && !isPresence(element, ctx)) {
            return rule(mono, optional.getType(), flattened());
        }
        return rule(mono, element, intoOptional(isSame(mono, element, ctx)));
    }

    @VisibleForTesting
    boolean isPresence(final TypeUse type, final ResolveCtx ctx) {
        return ctx.containerOf(type).filter(ContainerView::isPresence).isPresent();
    }

    @VisibleForTesting
    ScopeCodegen flattened() {
        return (operand, variable, body) ->
                CodeBlock.of("$L$Z.blockOptional()$Z.flatMap($N -> $L)", operand, variable, body);
    }

    @VisibleForTesting
    boolean isSame(final ContainerView mono, final TypeUse target, final ResolveCtx ctx) {
        return ctx.isSameType(mono.element().getType(), target.getType());
    }

    @VisibleForTesting
    ScopeCodegen intoOptional(final boolean isSame) {
        return passingOn(
                isSame,
                operand -> CodeBlock.of("$L$Z.blockOptional()", operand),
                (operand, variable, body) ->
                        CodeBlock.of("$L$Z.blockOptional()$Z.map($N -> $L)", operand, variable, body));
    }

    @VisibleForTesting
    ScopeCodegen intoNullable(final boolean isSame) {
        return passingOn(
                isSame,
                operand -> CodeBlock.of("$L$Z.block()", operand),
                (operand, variable, body) ->
                        CodeBlock.of("$L$Z.blockOptional()$Z.map($N -> $L)$Z.orElse(null)", operand, variable, body));
    }

    @VisibleForTesting
    Rule rule(final ContainerView mono, final TypeUse content, final ScopeCodegen codegen) {
        return mapping(PRESENT, "block", STEP, codegen, source(mono.getType()), present(mono.element(), content));
    }
}
