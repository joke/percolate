package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Place;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.reactor.FluxContainer.FLUX;
import static io.github.joke.percolate.reactor.FluxContainer.STREAM;
import static io.github.joke.percolate.reactor.MonoContainer.MONO;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.ScopeCodegen.passingOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Collects the elements of a Flux into a Mono of a sequence, without blocking: each element is converted on the Flux,
// and collectList gathers them. A List that can be changed is the result of collectList itself, each other sequence is
// made from it.
@AutoService(Extension.class)
@NoArgsConstructor
public final class CollectList implements ExpansionStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (!ctx.isType(target.getType(), MONO)) {
            return Stream.empty();
        }
        return goal
                .source()
                .flatMap(ctx::viewOf)
                .filter(view -> ctx.isType(view.getType().getType(), FLUX))
                .stream()
                .flatMap(flux -> ctx.containerOf(target.argument(0)).filter(ContainerView::isSequence).stream()
                        .flatMap(sequence -> answer(flux, sequence, ctx).stream()));
    }

    @VisibleForTesting
    Optional<Answer> answer(final ContainerView flux, final ContainerView sequence, final ResolveCtx ctx) {
        final var target = (Sequence) sequence.getContainer();
        if (target.close(STREAM, CodeBlock.of(""), sequence.getType(), ctx).isEmpty()) {
            return Optional.empty();
        }
        if (sequence.element().isNullable()) {
            return Optional.of(Refusal.at(this::nullElements));
        }
        final var isSame =
                ctx.isSameType(flux.element().getType(), sequence.element().getType());
        return Optional.of(mapping(
                EACH,
                "collectList",
                STEP,
                codegen(target, sequence.getType(), isSame, ctx),
                source(flux.getType()),
                each(flux.element(), sequence.element())));
    }

    @VisibleForTesting
    ScopeCodegen codegen(final Sequence target, final TypeUse targetType, final boolean isSame, final ResolveCtx ctx) {
        final var isList = ctx.isList(targetType.getType()) && !targetType.isUnmodifiable();
        final UnaryOperator<CodeBlock> collected = elements -> collect(elements, target, targetType, isList, ctx);
        return passingOn(
                isSame,
                collected,
                (operand, variable, body) ->
                        collected.apply(CodeBlock.of("$L$Z.map($N -> $L)", operand, variable, body)));
    }

    // A List that can be changed is the result of collectList itself, each other sequence is made from it.
    @VisibleForTesting
    CodeBlock collect(
            final CodeBlock elements,
            final Sequence target,
            final TypeUse targetType,
            final boolean isList,
            final ResolveCtx ctx) {
        final var collected = CodeBlock.of("$L$Z.collectList()", elements);
        if (isList) {
            return collected;
        }
        final var closed = target.close(STREAM, CodeBlock.of("collected.stream()"), targetType, ctx)
                .orElseThrow();
        return CodeBlock.of("$L$Z.map(collected -> $L)", collected, closed);
    }

    @VisibleForTesting
    Optional<String> nullElements(final Place place) {
        return place.isDeclared()
                ? Optional.of("the elements of " + place.description()
                        + " can be null, but a Flux cannot contain null. Remove @Nullable from"
                        + " the element type, and use a conversion whose result is not @Nullable")
                : Optional.empty();
    }
}
